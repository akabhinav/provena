import { metricsOf, testedCases } from "./summary";
import type { AgentVersion } from "@/lib/types";

export type Change = "WORSE" | "FIXED" | "NEW" | "SAME";
export interface CaseChange {
  caseId: string;
  title: string;
  change: Change;
  before: string;
  after: string;
  reasons: string[];
  runId: string | null;
}
export interface MetricChange {
  metric: string;
  before: number | null;
  after: number;
}

const ORDER: Change[] = ["WORSE", "FIXED", "NEW", "SAME"];

/** Compares the cases that both versions were tested with. What got worse comes first. */
export function casesBetween(before: AgentVersion, after: AgentVersion): CaseChange[] {
  const old = new Map(testedCases(before).map(({ item, result }) => [item.caseId, result]));
  return testedCases(after)
    .map(({ item, result }) => {
      const earlier = old.get(item.caseId);
      return {
        caseId: item.caseId,
        title: item.name,
        change: earlier ? changeOf(shareOf(earlier), shareOf(result)) : ("NEW" as const),
        before: earlier ? `${earlier.passed} of ${earlier.runs}` : "",
        after: `${result.passed} of ${result.runs}`,
        reasons: result.problems,
        runId: result.exampleRunId,
      };
    })
    .sort((one, other) => ORDER.indexOf(one.change) - ORDER.indexOf(other.change));
}

export function metricsBetween(before: AgentVersion, after: AgentVersion): MetricChange[] {
  const old = new Map(metricsOf(before).map((metric) => [metric.metric, metric.score]));
  return metricsOf(after).map(({ metric, score }) => ({
    metric,
    before: old.get(metric) ?? null,
    after: score,
  }));
}

/** The whole comparison in one sentence. */
export function sentenceFor(after: AgentVersion, cases: CaseChange[]): string {
  const count = (change: Change) => cases.filter((one) => one.change === change).length;
  const [worse, fixed] = [count("WORSE"), count("FIXED")];
  const name = `Version ${after.bundle.version}`;
  if (worse === 0 && fixed === 0) return `${name} does as well as before in every case.`;
  if (worse === 0) return `${name} is better: ${amount(fixed)} improved and nothing got worse.`;
  if (fixed === 0) return `Take care: ${amount(worse)} got worse in version ${after.bundle.version}.`;
  return `${name} is mixed: ${amount(fixed)} improved, but ${amount(worse)} got worse.`;
}

const amount = (number: number) => (number === 1 ? "1 case" : `${number} cases`);
const shareOf = (result: { passed: number; runs: number }) => (result.runs ? result.passed / result.runs : 0);

function changeOf(before: number, after: number): Change {
  if (after === before) return "SAME";
  return after < before ? "WORSE" : "FIXED";
}
