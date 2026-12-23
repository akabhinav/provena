import type { Step, StepKind } from "@/lib/types";
import { STEP_WORDS } from "@/lib/words";

/** The second line of a step in the picture. */
const TEXTS: Partial<Record<StepKind, (step: Step) => string>> = {
  tool: (step) => step.tool ?? "Choose a tool",
  agent: (step) => step.agent ?? "Choose an agent",
  each: (step) => `For each: ${step.agent ?? step.tool ?? "choose what to do"}`,
  together: (step) => `${step.calls?.length ?? 0} at the same time`,
  vote: (step) => `${step.calls?.length ?? 0} agents choose`,
  repeat: (step) => `Up to ${step.times ?? 3} rounds`,
  model: (step) => (step.fields ? `Gives ${Object.keys(step.fields).join(", ")}` : "A model writes a text"),
  wait: (step) => waitText(step.minutes),
};

export function stepText(step: Step): string {
  return TEXTS[step.kind]?.(step) ?? STEP_WORDS[step.kind];
}

function waitText(minutes: Step["minutes"] = 0): string {
  if (typeof minutes === "string") return "As long as a value says";
  if (minutes % 1440 === 0) return `${minutes / 1440} days`;
  return minutes % 60 === 0 ? `${minutes / 60} hours` : `${minutes} minutes`;
}
