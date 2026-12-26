import { expect, test } from "vitest";
import { needsOf, summaryOf } from "./needs";
import type { QualityAlert } from "@/features/quality/live-types";
import type { AgentSummary, Approval } from "@/lib/types";

const approval = (approvalId: string, approverRole: string, createdAt: string) =>
  ({
    approvalId,
    approverRole,
    createdAt,
    agentName: "Payer",
    kind: "APPROVAL",
    tool: "refunds.create",
    arguments: { ticket_id: "TK-1", amount: 2400 },
    reason: "",
  }) as unknown as Approval;
const alert = {
  alertId: "q",
  agentId: "a",
  agentName: "Helper",
  metric: "tone",
  average: 0.3,
  alertBelow: 0.7,
};
const paused = { agentId: "p", name: "Watcher", isPaused: true } as AgentSummary;

test("a person sees only the approvals that they may decide, the oldest first", () => {
  const approvals = [
    approval("new", "manager", "2026-12-26T09:00:00Z"),
    approval("not mine", "admin", "2026-12-26T07:00:00Z"),
    approval("old", "manager", "2026-12-26T08:00:00Z"),
  ];
  const needs = needsOf({ approvals, alerts: [alert as QualityAlert], agents: [paused] }, ["manager"]);
  expect(needs.map((need) => need.key)).toEqual(["old", "new", "q", "p"]);
  expect(needs[0]?.text).toBe("Refunds create, ticket id TK-1, amount 2400");
});

test("one sentence says how things are", () => {
  expect(summaryOf(0, 0)).toBe("Nothing needs you right now.");
  expect(summaryOf(0, 2)).toBe("2 actions wait for colleagues.");
  expect(summaryOf(1, 2)).toBe("One thing needs you.");
});
