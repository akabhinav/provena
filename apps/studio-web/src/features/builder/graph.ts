import type { Edge, Node } from "@xyflow/react";
import { stepText } from "./step-text";
import { CAN_FAIL } from "./steps";
import type { Memory } from "@/lib/memory";
import type { AgentSpec, DesignProblem, Step, StepKind } from "@/lib/types";
import { AUTONOMY_WORDS, MEMORY_WORDS, TIER_WORDS, TYPE_WORDS, type Tone } from "@/lib/words";

export type PartKind =
  "start" | "agent" | "tool" | "knowledge" | "team" | "sandbox" | "memory" | "skill" | "finish" | "step";
export type PartData = {
  kind: PartKind;
  title: string;
  text: string;
  tone: Tone;
  problems: number;
  step?: StepKind;
  hasOtherwise?: boolean;
  canFail?: boolean;
  isEnd?: boolean;
};
export type PartNode = Node<PartData, "part">;
export interface Graph {
  nodes: PartNode[];
  edges: Edge[];
}

const COLUMN = 264;
const ROW = 104;
const LANE = 280;
const LEVEL = 96;
const AUTONOMY_TONES = { suggest: "plain", ask_first: "warn", act: "accent" } as const;

/** Draws a spec. The picture is always made from the spec, so the two can never disagree. */
export function toGraph(spec: AgentSpec, problems: DesignProblem[]): Graph {
  const count = (id: string) => problems.filter((problem) => partOf(problem.path) === id).length;
  const graph = spec.type === "workflow" ? stepGraph(spec) : agentGraph(spec);
  for (const node of graph.nodes) node.data.problems = count(node.id);
  return graph;
}

/** The part of the picture that a path in the spec belongs to. */
export function partOf(path: string): string {
  const [, group = "", index] = path.split("/");
  if (["tools", "team", "steps", "skills"].includes(group))
    return index === undefined ? "agent" : `${group}/${index}`;
  if (["knowledge", "sandbox", "memory"].includes(group)) return group;
  if (group === "watch") return "start";
  return ["limits", "guardrails", "release", "rollout"].includes(group) ? "finish" : "agent";
}

/** What the agent can use: tools, documents, other agents and a sandbox. */
function helperParts(spec: AgentSpec): PartNode[] {
  return [
    ...(spec.tools ?? []).map((tool, index) =>
      part(`tools/${index}`, "tool", {
        title: tool.name,
        text: AUTONOMY_WORDS[tool.autonomy],
        tone: AUTONOMY_TONES[tool.autonomy],
      }),
    ),
    ...(spec.knowledge?.length
      ? [part("knowledge", "knowledge", { title: "Knowledge", text: spec.knowledge.join(", ") })]
      : []),
    ...(spec.team ?? []).map((member, index) =>
      part(`team/${index}`, "team", { title: member.agent, text: member.purpose }),
    ),
    ...(spec.memory ? [part("memory", "memory", { title: "Memory", text: memoryText(spec.memory) })] : []),
    ...(spec.skills ?? []).map((skill, index) =>
      part(`skills/${index}`, "skill", { title: skill.name, text: skill.when }),
    ),
    ...(spec.sandbox
      ? [
          part("sandbox", "sandbox", {
            title: "Sandbox",
            text: `${spec.sandbox.seconds ?? 60} seconds at most`,
          }),
        ]
      : []),
  ];
}

function agentGraph(spec: AgentSpec): Graph {
  const helpers = helperParts(spec);
  helpers.forEach((node, row) => (node.position = { x: COLUMN * 2, y: row * ROW }));
  const middle = (Math.max(helpers.length, 1) - 1) * ROW * 0.5;
  const start = part("start", "start", {
    title: startTitle(spec),
    text: spec.watch?.schedule ?? TYPE_WORDS[spec.type].text,
  });
  const agent = part("agent", "agent", {
    title: spec.name,
    text: TIER_WORDS[spec.model.tier],
    tone: "accent",
  });
  const finish = part("finish", "finish", { title: "Checks and limits", text: limitText(spec) });
  start.position = { x: 0, y: middle };
  agent.position = { x: COLUMN, y: middle };
  finish.position = { x: COLUMN, y: middle + ROW * 1.5 };
  return {
    nodes: [start, agent, finish, ...helpers],
    edges: [
      { ...line("start", "agent"), sourceHandle: "next" },
      { ...line("agent", "finish"), sourceHandle: "down", targetHandle: "up" },
      ...helpers.map((node) => ({ ...line("agent", node.id), sourceHandle: "next", type: "smoothstep" })),
    ],
  };
}

/** The steps run from the top to the bottom. What they may use stands in a column beside them. */
function stepGraph(spec: AgentSpec): Graph {
  const steps = spec.steps ?? [];
  const places = placesOf(steps);
  const nodes = steps.map((step, index) => {
    const node = part(`steps/${index}`, "step", { title: step.title ?? step.id, text: stepText(step) });
    const { level = 0, lane = 0 } = places.get(step.id) ?? {};
    node.position = { x: (lane + 1) * LANE, y: level * LEVEL };
    node.data.step = step.kind;
    node.data.hasOtherwise = step.kind === "decision" || step.kind === "repeat";
    node.data.canFail = CAN_FAIL.includes(step.kind);
    node.data.isEnd = step.kind === "end";
    return node;
  });
  return {
    nodes: [...nodes, ...toolColumn(spec)],
    edges: steps.flatMap((step, at) => linesOf(step, at, steps)),
  };
}

/** The rights and limits of a workflow belong to no single step, because all steps share them. */
function toolColumn(spec: AgentSpec): PartNode[] {
  const finish = part("finish", "finish", { title: "Checks and limits", text: limitText(spec) });
  const column = [finish, ...helperParts(spec)];
  column.forEach((node, at) => {
    node.position = { x: -LANE * 0.15, y: at * LEVEL * 0.8 };
    node.data.isEnd = true;
  });
  return column;
}

function linesOf(step: Step, index: number, steps: Step[]): Edge[] {
  const isDecision = step.kind === "decision";
  const isRepeat = step.kind === "repeat";
  return [
    { to: step.next, handle: "next", label: isDecision ? "Yes" : isRepeat ? "Good" : undefined },
    {
      to: isDecision || isRepeat ? step.otherwise : undefined,
      handle: "otherwise",
      label: isRepeat ? "After the last round" : "No",
    },
    { to: isRepeat ? step.back_to : undefined, handle: "back_to", label: "Again" },
    { to: step.on_failure, handle: "on_failure", label: "If it fails" },
  ].flatMap(({ to, handle, label }) => {
    const target = steps.findIndex((other) => other.id === to);
    if (!to || target < 0) return [];
    const edge = {
      ...line(`steps/${index}`, `steps/${target}`),
      id: `${index}-${handle}`,
      sourceHandle: handle,
      label,
    };
    return [
      {
        ...edge,
        type: "smoothstep",
        ...(["on_failure", "back_to"].includes(handle) && { style: { strokeDasharray: "5 4" } }),
      },
    ];
  });
}

/**
 * The usual way keeps its lane, and other ways stand on its right. The last way out gets the nearest
 * lane, so that the lines of earlier ones pass above it and never behind another step.
 */
function placesOf(steps: Step[]): Map<string, { level: number; lane: number }> {
  const levels = depths(steps);
  const levelOf = (id: string) => levels.get(id) ?? 0;
  const lanes = new Map<string, number>();
  const taken = new Set<string>();
  const give = (id: string, wished: number, from: number) => {
    const length = Math.max(1, levelOf(id) - from + 1);
    const way = (lane: number) => Array.from({ length }, (_, at) => `${levelOf(id) - at}/${lane}`);
    let lane = wished;
    while (way(lane).some((place) => taken.has(place))) lane++;
    way(lane).forEach((place) => taken.add(place));
    lanes.set(id, lane);
    return lane;
  };
  const follow = (first: string | undefined, wished: number, from: number) => {
    const passed: Step[] = [];
    let lane = wished;
    let step = steps.find((other) => other.id === first);
    while (step && !lanes.has(step.id)) {
      const before = passed.at(-1);
      lane = give(step.id, lane, before ? levelOf(before.id) + 1 : from);
      passed.push(step);
      const next = step.next;
      step = steps.find((other) => other.id === next);
    }
    for (const { id, otherwise, on_failure } of passed.reverse()) {
      follow(otherwise, (lanes.get(id) ?? 0) + 1, levelOf(id));
      follow(on_failure, (lanes.get(id) ?? 0) + 1, levelOf(id));
    }
  };
  for (const step of [...steps].sort((one, other) => levelOf(one.id) - levelOf(other.id))) {
    follow(step.id, 0, levelOf(step.id));
  }
  return new Map(steps.map(({ id }) => [id, { level: levelOf(id), lane: lanes.get(id) ?? 0 }]));
}

/**
 * The longest way to each step, so that every line points down. A step that nothing leads to
 * stands at the top. A draft may hold a circle, so no step moves further than there are steps.
 */
function depths(steps: Step[]): Map<string, number> {
  const found = new Map(steps.map((step) => [step.id, 0]));
  for (let round = 1; round < steps.length; round++) {
    let hasMoved = false;
    for (const step of steps) {
      const following = Math.min(steps.length - 1, (found.get(step.id) ?? 0) + 1);
      for (const next of [step.next, step.otherwise, step.on_failure]) {
        if (!next || (found.get(next) ?? following) >= following) continue;
        found.set(next, following);
        hasMoved = true;
      }
    }
    if (!hasMoved) break;
  }
  return found;
}

function memoryText({ kinds, shared }: Memory): string {
  const names = kinds.map((kind) => MEMORY_WORDS[kind].title.toLowerCase()).join(", ");
  return shared ? `${names}, shared` : names;
}

function startTitle(spec: AgentSpec): string {
  if (spec.type === "watcher") return "On a schedule";
  return spec.type === "assistant" ? "A person writes" : "A task arrives";
}

function limitText(spec: AgentSpec): string {
  const { steps, cost } = spec.limits;
  return `${steps} steps, ${cost.amount} ${cost.currency} a run`;
}

interface Look {
  title: string;
  text: string;
  tone?: Tone;
}

function part(id: string, kind: PartKind, { title, text, tone = "plain" }: Look): PartNode {
  return { id, type: "part", position: { x: 0, y: 0 }, data: { kind, title, text, tone, problems: 0 } };
}

function line(source: string, target: string): Edge {
  return { id: `${source}>${target}`, source, target };
}
