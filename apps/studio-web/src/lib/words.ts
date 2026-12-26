import type { MemoryKind } from "./memory";
import type { Domain } from "./templates";
import type { AgentType, Autonomy, Risk, RunStatus, StepKind, Tier } from "./types";

/** All words for people stand here, so the same thing has the same name on every page. */
export const TYPE_WORDS: Record<AgentType, { title: string; text: string }> = {
  task: { title: "Task", text: "Does one job from start to end" },
  assistant: { title: "Assistant", text: "Talks with people" },
  workflow: { title: "Workflow", text: "Follows fixed steps" },
  watcher: { title: "Watcher", text: "Looks for something on a schedule" },
  team: { title: "Team lead", text: "Gives parts of a task to other agents" },
  code: { title: "Code", text: "Writes and runs small programs in a sandbox" },
  browser: { title: "Browser", text: "Uses web pages in a sandbox" },
  custom: { title: "Custom", text: "Your own container" },
};

export const DOMAIN_WORDS: Record<Domain, string> = {
  hr: "HR",
  payroll: "Payroll",
  it: "IT",
  finance: "Finance",
  procurement: "Procurement",
  support: "Customer support",
  sales: "Sales",
  legal: "Legal",
  marketing: "Marketing",
  operations: "Operations",
};
export const STEP_WORDS: Record<StepKind, string> = {
  tool: "Use a tool",
  model: "Let a model write",
  agent: "Hand to an agent",
  together: "Do several at once",
  each: "Do for each item",
  vote: "Let agents vote",
  repeat: "Repeat until good",
  wait: "Wait",
  decision: "Decide",
  end: "End",
};

export const MEMORY_WORDS: Record<MemoryKind, { title: string; text: string }> = {
  facts: { title: "Facts", text: "What is true and stays true" },
  lessons: { title: "Lessons", text: "How to do the work better next time" },
  people: { title: "People", text: "What the person it talks to likes. Only that person sees it" },
  cases: { title: "Past cases", text: "What came in and how it ended. Saved without the agent" },
};

export const AUTONOMY_WORDS: Record<Autonomy, string> = {
  suggest: "Only suggests",
  ask_first: "Asks a person first",
  act: "Acts alone within limits",
};
export const RISK_WORDS: Record<Risk, string> = {
  read: "Reads",
  write: "Changes data",
  money: "Moves money",
};
export const TIER_WORDS: Record<Tier, string> = {
  fast: "Fast and cheap",
  balanced: "Balanced",
  deep: "Deep thinking",
};
export const STATUS_WORDS: Record<RunStatus, { text: string; tone: Tone }> = {
  QUEUED: { text: "Waiting to start", tone: "plain" },
  RUNNING: { text: "Working", tone: "accent" },
  WAITING: { text: "Needs a person", tone: "warn" },
  FINISHED: { text: "Finished", tone: "good" },
  FAILED: { text: "Failed", tone: "bad" },
  STOPPED: { text: "Stopped", tone: "plain" },
};
export type Tone = "plain" | "accent" | "good" | "warn" | "bad";

/** A draft that somebody tries has a number below zero. */
export const versionWords = (version: number) => (version < 0 ? "draft" : `version ${version}`);

/** Another program starts a run with JSON. People read its words, without the signs around them. */
export const runTitle = (title: string) =>
  title.startsWith("{")
    ? title.replace(/[{}"]/g, "").replace(/_/g, " ").trim() || "Started by itself"
    : title;

export function money(amount: number, currency: string): string {
  const digits = amount !== 0 && Math.abs(amount) < 1 ? 4 : 2;
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency,
    maximumFractionDigits: digits,
  }).format(amount);
}

export function ago(time: string, now = Date.now()): string {
  const seconds = Math.round((now - new Date(time).getTime()) / 1000);
  if (seconds < 60) return "just now";
  if (seconds < 3600) return `${Math.floor(seconds / 60)} min ago`;
  if (seconds < 86_400) return `${Math.floor(seconds / 3600)} h ago`;
  return new Date(time).toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" });
}

export function duration(millis: number): string {
  if (millis < 1000) return `${millis} ms`;
  return millis < 60_000 ? `${(millis / 1000).toFixed(1)} s` : `${Math.floor(millis / 60_000)} min`;
}
