import type { RunSummary } from "@/lib/types";
import type { Tone } from "@/lib/words";

export type Verdict = "SAME" | "DIFFERENT" | "AGENT_BETTER" | "PEOPLE_BETTER";

export interface Trial {
  trialId: string;
  agentId: string;
  version: number;
  name: string;
  startedBy: string;
  createdAt: string;
}
export interface TrialCase {
  run: RunSummary;
  input: string;
  peopleDid: string;
  agentSaid: string | null;
  actions: { tool: string; arguments: Record<string, unknown>; wouldAsk: boolean }[];
  verdict: Verdict | null;
  reason: string | null;
  decidedBy: string | null;
}
export interface TrialView {
  trial: Trial;
  cases: TrialCase[];
}

export const VERDICT_WORDS: Record<Verdict, { text: string; tone: Tone }> = {
  SAME: { text: "Same decision", tone: "good" },
  DIFFERENT: { text: "Different decision", tone: "warn" },
  AGENT_BETTER: { text: "The agent was right", tone: "accent" },
  PEOPLE_BETTER: { text: "People were right", tone: "bad" },
};
