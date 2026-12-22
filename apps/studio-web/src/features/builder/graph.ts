import type { Edge, Node } from "@xyflow/react";
import type { AgentSpec, DesignProblem, Step } from "@/lib/types";
import { AUTONOMY_WORDS, TIER_WORDS, TYPE_WORDS, type Tone } from "@/lib/words";

export type PartKind = "start" | "agent" | "tool" | "knowledge" | "team" | "sandbox" | "finish" | "step";
export type PartData = {
  kind: PartKind;
  title: string;
  text: string;
  tone: Tone;
  problems: number;
  hasOtherwise?: boolean;
  isEnd?: boolean;
};
export type PartNode = Node<PartData, "part">;
export interface Graph {
  nodes: PartNode[];
  edges: Edge[];
}

const COLUMN = 300;
const ROW = 104;
const AUTONOMY_TONES = { suggest: "plain", ask_first: "warn", act: "accent" } as const;

/** Draws a spec. The picture is always made from the spec, so the two can never disagree. */
export function toGraph(spec: AgentSpec, problems: DesignProblem[]): Graph {
  const count = (id: string) => problems.filter((problem) => partOf(problem.path) === id).length;
  const graph = spec.type === "workflow" ? stepGraph(spec.steps ?? []) : agentGraph(spec);
  for (const node of graph.nodes) node.data.problems = count(node.id);
  return graph;
}

/** The part of the picture that a path in the spec belongs to. */
export function partOf(path: string): string {
  const [, group = "", index] = path.split("/");
  if (["tools", "team", "steps"].includes(group)) return index === undefined ? "agent" : `${group}/${index}`;
  if (group === "knowledge" || group === "sandbox") return group;
  if (group === "watch") return "start";
  return ["limits", "guardrails", "release", "rollout"].includes(group) ? "finish" : "agent";
}

function agentGraph(spec: AgentSpec): Graph {
  const helpers: PartNode[] = [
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
    ...(spec.sandbox
      ? [
          part("sandbox", "sandbox", {
            title: "Sandbox",
            text: `${spec.sandbox.seconds ?? 60} seconds at most`,
          }),
        ]
      : []),
  ];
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

function stepGraph(steps: Step[]): Graph {
  const depth = depths(steps);
  const rows = new Map<number, number>();
  const nodes = steps.map((step, index) => {
    const column = depth.get(step.id) ?? 0;
    const row = rows.get(column) ?? 0;
    rows.set(column, row + 1);
    const node = part(`steps/${index}`, "step", { title: step.title ?? step.id, text: stepText(step) });
    node.position = { x: column * COLUMN * 0.95, y: row * ROW * 1.3 };
    node.data.hasOtherwise = step.kind === "decision";
    node.data.isEnd = step.kind === "end";
    return node;
  });
  const idOf = new Map(steps.map((step, index) => [step.id, `steps/${index}`]));
  const edges = steps.flatMap((step, index) =>
    [
      { to: step.next, handle: "next", label: step.kind === "decision" ? "Yes" : undefined },
      { to: step.kind === "decision" ? step.otherwise : undefined, handle: "otherwise", label: "No" },
    ].flatMap(({ to, handle, label }) => {
      const target = to ? idOf.get(to) : undefined;
      if (!target) return [];
      return [{ ...line(`steps/${index}`, target), id: `${index}-${handle}`, sourceHandle: handle, label }];
    }),
  );
  return { nodes, edges };
}

/** How many steps away from the first one. A step that nothing leads to stands at the start. */
function depths(steps: Step[]): Map<string, number> {
  const found = new Map<string, number>();
  const byId = new Map(steps.map((step) => [step.id, step]));
  let layer = steps[0] ? [steps[0].id] : [];
  for (let depth = 0; layer.length > 0; depth++) {
    const following: string[] = [];
    for (const id of layer) {
      const step = byId.get(id);
      if (!step || found.has(id)) continue;
      found.set(id, depth);
      following.push(...[step.next, step.otherwise].filter((next) => next !== undefined));
    }
    layer = following;
  }
  return found;
}

function stepText(step: Step): string {
  if (step.kind === "tool") return step.tool ?? "Choose a tool";
  if (step.kind === "decision") return "Decision";
  return step.kind === "model" ? "A model writes a text" : "End";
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
