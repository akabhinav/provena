import { expect, test } from "vitest";
import { isSettled, numbersOf } from "./numbers";
import type { TrialCase, Verdict } from "./types";

function oldCase(verdict: Verdict | null, wouldAsk: boolean, status = "FINISHED"): TrialCase {
  const run = { status, cost: 2, createdAt: "2026-01-01T10:00:00Z", finishedAt: "2026-01-01T10:00:04Z" };
  return {
    run: run as TrialCase["run"],
    input: "Check",
    peopleDid: "Paid",
    agentSaid: "Done",
    actions: [{ tool: "payments.schedule", arguments: {}, wouldAsk }],
    verdict,
    reason: null,
    decidedBy: null,
  };
}

test("the numbers count what was the same and what the agent would do alone", () => {
  const numbers = numbersOf([
    oldCase("SAME", false),
    oldCase("AGENT_BETTER", true),
    oldCase(null, false, "FAILED"),
  ]);
  expect(numbers).toMatchObject({ all: 3, over: 3, compared: 2, same: 1, agentBetter: 1, alone: 1, cost: 6 });
  expect(numbers.seconds).toBe(4);
});

test("the page waits for the judge, but not for ever", () => {
  const end = new Date("2026-01-01T10:00:04Z").getTime();
  expect(isSettled(oldCase(null, false), end + 1_000)).toBe(false);
  expect(isSettled(oldCase(null, false), end + 6 * 60_000)).toBe(true);
  expect(isSettled(oldCase("SAME", false), end)).toBe(true);
});
