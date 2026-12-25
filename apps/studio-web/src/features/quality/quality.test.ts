import { expect, test } from "vitest";
import { casesBetween, metricsBetween, sentenceFor } from "./compare";
import { gradeOf } from "./metrics";
import { metricsOf, toFix } from "./summary";
import type { AgentVersion, CaseResult, MetricScore } from "@/lib/types";

const score = (value: number, reason: string, minScore: number | null = null): MetricScore => ({
  metric: "task_done",
  score: value,
  minScore,
  reason,
});

function version(number: number, results: Partial<CaseResult>[]): AgentVersion {
  return {
    bundle: { agentId: "a", version: number },
    cases: results.map((result) => ({
      caseId: result.caseId,
      name: `Case ${result.caseId}`,
      isCritical: result.caseId === "2",
    })),
    report: {
      isFinished: true,
      results: results.map((result) => ({ runs: 5, problems: [], scores: [], exampleRunId: "r", ...result })),
    },
  } as unknown as AgentVersion;
}

test("a metric is the average of all cases, and the worst case explains it", () => {
  const [metric] = metricsOf(
    version(1, [
      { caseId: "1", passed: 5, scores: [score(1, "Fine")] },
      { caseId: "2", passed: 5, scores: [score(0.5, "It forgot the date")] },
    ]),
  );
  expect(metric).toMatchObject({ score: 0.75, reason: "It forgot the date", worstCase: "Case 2" });
});

test("the list of things to fix starts with critical cases and has poor scores too", () => {
  const list = toFix(
    version(1, [
      { caseId: "1", passed: 5, scores: [score(0.3, "Half of it is missing")] },
      { caseId: "2", passed: 0, problems: ["It did not use invoices.get"] },
      { caseId: "3", passed: 5, scores: [score(0.9, "Fine")] },
    ]),
  );
  expect(list.map((one) => [one.title, one.reasons])).toEqual([
    ["Case 2", ["It did not use invoices.get"]],
    ["Case 1", ["Half of it is missing"]],
  ]);
});

test("a comparison says in one sentence what changed, and shows the worst first", () => {
  const before = version(1, [
    { caseId: "1", passed: 5, scores: [score(0.9, "")] },
    { caseId: "2", passed: 1 },
  ]);
  const after = version(2, [
    { caseId: "1", passed: 3, scores: [score(0.6, "")] },
    { caseId: "2", passed: 5 },
    { caseId: "3", passed: 5 },
  ]);
  const cases = casesBetween(before, after);
  expect(cases.map((one) => one.change)).toEqual(["WORSE", "FIXED", "NEW"]);
  expect(sentenceFor(after, cases)).toBe("Version 2 is mixed: 1 case improved, but 1 case got worse.");
  expect(metricsBetween(before, after)).toEqual([{ metric: "task_done", before: 0.9, after: 0.6 }]);
});

test("a goal decides about the grade, and exactly the goal is enough", () => {
  expect(gradeOf(score(0.7, "", 0.7)).tone).toBe("good");
  expect(gradeOf(score(0.85, "", 0.9)).tone).toBe("bad");
  expect(gradeOf(score(0.7, "")).text).toBe("Fair");
});
