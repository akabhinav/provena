import { gradeOf } from "./metrics";
import type { AgentVersion, CaseResult, MetricScore, TestCase } from "@/lib/types";

export interface MetricSummary extends MetricScore {
  /** The case with the lowest score, which gives the reason. */
  worstCase: string;
  runId: string | null;
}
export interface ToFix {
  title: string;
  reasons: string[];
  isCritical: boolean;
  caseId: string;
  runId: string | null;
}

type TestedCase = { item: TestCase & { caseId: string }; result: CaseResult };

export function testedCases(version: AgentVersion): TestedCase[] {
  const results = new Map(version.report?.results.map((result) => [result.caseId, result]));
  return version.cases.flatMap((item) => {
    const result = results.get(item.caseId);
    return result ? [{ item, result }] : [];
  });
}

/** One score for each metric over all cases of a version, the lowest first. */
export function metricsOf(version: AgentVersion): MetricSummary[] {
  const all = testedCases(version).flatMap(({ item, result }) =>
    (result.scores ?? []).map((score) => ({ ...score, worstCase: item.name, runId: result.exampleRunId })),
  );
  const names = [...new Set(all.map((score) => score.metric))];
  return names
    .map((name) => {
      const scores = all.filter((score) => score.metric === name);
      const worst = scores.reduce((low, score) => (score.score < low.score ? score : low));
      const mean = scores.reduce((sum, score) => sum + score.score, 0) / scores.length;
      return { ...worst, score: mean };
    })
    .sort((one, other) => one.score - other.score);
}

/** What a person should look at next. Critical cases come first. */
export function toFix(version: AgentVersion): ToFix[] {
  return testedCases(version)
    .map(({ item, result }) => {
      const low = (result.scores ?? []).filter(
        (score) => score.minScore === null && gradeOf(score).tone === "bad",
      );
      return {
        title: item.name,
        reasons: [...result.problems, ...low.map((score) => score.reason)],
        isCritical: item.isCritical,
        caseId: item.caseId,
        runId: result.exampleRunId,
      };
    })
    .filter((one) => one.reasons.length > 0)
    .sort((one, other) => Number(other.isCritical) - Number(one.isCritical));
}

/** One line for the copilot: which case, and what was wrong with it. */
export function reportOf({ title, reasons }: ToFix): string {
  return `${title}: ${reasons.join(" ")}`;
}
