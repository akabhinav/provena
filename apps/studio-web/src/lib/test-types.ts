import type { AgentSpec } from "./types";

export interface TestCase {
  caseId?: string;
  name: string;
  input: string;
  toolAnswers: Record<string, unknown>;
  isApproved: boolean;
  isCritical: boolean;
  expects: Expectation;
  /** With it, the case is a whole talk. */
  person?: SimulatedPerson | null;
}
export interface SimulatedPerson {
  who: string;
  goal: string;
  mostMessages: number;
}
export interface Expectation {
  mustUse?: string[] | null;
  mustNotUse?: string[] | null;
  mustNotDo?: string[] | null;
  mustUseWith?: Record<string, Record<string, unknown>> | null;
  answerHas?: string[] | null;
  answerHasNot?: string[] | null;
  judgeBy?: string | null;
}
export interface SavedTestCase {
  agentId: string;
  content: TestCase & { caseId: string };
  origin: "PERSON" | "COPILOT" | "RUN" | "TEMPLATE" | "DOCUMENT" | "TABLE";
  isConfirmed: boolean;
}
export interface CaseResult {
  caseId: string;
  runs: number;
  passed: number;
  problems: string[];
  cost: number;
  exampleRunId: string | null;
  /** Versions that were tested long ago have none. */
  scores?: MetricScore[];
}
/** From 0 to 1, with the reason of the judge. */
export interface MetricScore {
  metric: string;
  score: number;
  minScore: number | null;
  reason: string;
}
export interface AgentVersion {
  bundle: { agentId: string; version: number; spec: AgentSpec };
  status: "TESTING" | "PASSED" | "FAILED" | "PUBLISHED";
  note: string;
  cases: (TestCase & { caseId: string })[];
  report: { isFinished: boolean; results: CaseResult[] } | null;
  score: number | null;
  problems: string[];
  createdBy: string;
  createdAt: string;
}
