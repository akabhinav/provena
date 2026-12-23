import type { SpecChange, Step, StepKind, Tool } from "@/lib/types";
import { STEP_WORDS } from "@/lib/words";

/** Kinds that can go wrong, so they may have a plan B. */
export const CAN_FAIL: StepKind[] = ["tool", "model", "agent", "together", "each", "vote"];
const LINKS = ["next", "otherwise", "on_failure"] as const;
/** The way back of a repeat is a line too, but nothing comes later because of it. */
const ALL_LINKS = [...LINKS, "back_to"] as const;

const READS_TEXT: StepKind[] = ["model", "agent", "vote"];

const FIRST_VALUES: Partial<Record<StepKind, Partial<Step>>> = {
  wait: { minutes: 60 },
  together: { calls: [] },
  vote: { calls: [], choices: ["yes", "no"] },
  repeat: { times: 3, when: { left: "", is: "equal", right: true } },
  decision: { when: { left: "", is: "equal", right: "" } },
};

/**
 * Adds a step behind another one. The new step takes over the old line, so the picture stays whole.
 */
export function addStep(steps: Step[], kind: StepKind, after?: number): SpecChange[] {
  let number = steps.length + 1;
  while (steps.some((step) => step.id === `step_${number}`)) number++;
  const made: Step = { id: `step_${number}`, kind, title: STEP_WORDS[kind], ...FIRST_VALUES[kind] };
  const before = after === undefined ? undefined : steps[after];
  if (!before || before.kind === "end") return [{ kind: "add", path: "/steps", value: made }];
  if (before.next && kind !== "end") made.next = before.next;
  // An end behind a step that already leads somewhere would cut that way off.
  const isLinked = kind !== "end" || !before.next;
  return [
    { kind: "add", path: "/steps", value: made },
    ...(isLinked ? [{ kind: "set", path: `/steps/${after}/next`, value: made.id } as const] : []),
  ];
}

/** Gives a step another short name, and changes every line and every value that uses it. */
export function renameStep(steps: Step[], index: number, name: string): SpecChange[] {
  const old = steps[index]?.id;
  if (!old || steps.some((step) => step.id === name)) {
    return [{ kind: "set", path: `/steps/${index}/id`, value: name }];
  }
  const place = new RegExp(`(\\{\\{\\s*steps\\.)${old}(?=[.\\s}])`, "g");
  const text = JSON.stringify(steps).replace(place, (_, start: string) => `${start}${name}`);
  const renamed = (JSON.parse(text) as Step[]).map((step, at) =>
    relink(at === index ? { ...step, id: name } : step, old, name),
  );
  return [{ kind: "set", path: "/steps", value: renamed }];
}

/** Takes a step out and joins what stood before it with what comes after it. */
export function removeStep(steps: Step[], index: number): SpecChange[] {
  const gone = steps[index];
  if (!gone) return [];
  const rest = steps.filter((_, at) => at !== index).map((step) => relink(step, gone.id, gone.next));
  return [{ kind: "set", path: "/steps", value: rest }];
}

function relink(step: Step, from: string, to?: string): Step {
  const changed = { ...step };
  for (const link of ALL_LINKS) {
    if (changed[link] !== from) continue;
    if (to && to !== step.id) changed[link] = to;
    else delete changed[link];
  }
  return changed;
}

/** The values that a step may use: the input, and what every step before it gives. */
export function valuesFor(steps: Step[], index: number): string[] {
  const self = steps[index];
  if (!self) return [];
  const before = steps.filter((step) => step.id !== self.id && leadsTo(steps, step, self.id));
  // A text may also name what came out of the round before. The first round has nothing there yet.
  const lastRound = READS_TEXT.includes(self.kind)
    ? steps.filter((step) => !before.includes(step) && comesRound(steps, step, self))
    : [];
  return [
    "input.field",
    ...(self.kind === "each" ? ["item", "item.field"] : []),
    ...[...before, ...lastRound].flatMap(resultsOf),
  ];
}

function comesRound(steps: Step[], from: Step, self: Step): boolean {
  return steps.some((step) => {
    const start = steps.find((other) => other.id === step.back_to);
    return (
      !!start &&
      (from === step || leadsTo(steps, from, step.id)) &&
      (start === self || leadsTo(steps, start, self.id))
    );
  });
}

function resultsOf(step: Step): string[] {
  const at = (name: string) => `steps.${step.id}.${name}`;
  const error = step.on_failure ? [at("error")] : [];
  switch (step.kind) {
    case "tool":
      return [at("field"), ...error];
    case "agent":
      return [at("text"), ...error];
    case "model":
      return [...(step.fields ? Object.keys(step.fields).map(at) : [at("text")]), ...error];
    case "each":
      return [at("results"), at("done"), at("failed"), ...error];
    case "vote":
      return [
        ...["winner", "votes", "is_clear"].map(at),
        ...(step.calls ?? []).map((call) => at(`${call.name}.text`)),
        ...error,
      ];
    case "repeat":
      return [at("round"), at("is_good")];
    case "together":
      return [
        ...(step.calls ?? []).map((call) => at(`${call.name}.${call.agent ? "text" : "field"}`)),
        ...error,
      ];
    default:
      return [];
  }
}

function leadsTo(steps: Step[], from: Step, to: string): boolean {
  const seen = new Set<string>();
  const open = LINKS.map((link) => from[link]);
  while (open.length > 0) {
    const id = open.pop();
    if (!id || seen.has(id)) continue;
    if (id === to) return true;
    seen.add(id);
    const step = steps.find((other) => other.id === id);
    if (step) open.push(...LINKS.map((link) => step[link]));
  }
  return false;
}

/** The first rights of a tool. One that changes something starts as careful as possible. */
export function firstGrant(name: string, risk?: Tool["risk"]) {
  return risk === "read"
    ? { name, autonomy: "act" as const }
    : { name, autonomy: "ask_first" as const, approver: "role:manager" };
}

/** Keeps numbers and yes or no as they are meant. Everything else, also a place, is text. */
export function readValue(text: string, type?: string): unknown {
  if ((type === "number" || type === "integer") && text.trim() !== "" && !Number.isNaN(Number(text))) {
    return Number(text);
  }
  return type === "boolean" && /^(true|false)$/.test(text) ? text === "true" : text;
}
