import { expect, test } from "vitest";
import { actionsIn, changesIn } from "./facts";
import type { AuditEvent } from "./use-audit";

const event = (action: string, details: Record<string, unknown>): AuditEvent => ({
  happenedAt: "2026-01-01T10:00:00Z",
  actor: "asha",
  action,
  subject: "payments.schedule",
  details,
});
const send = (callId: string, byPerson: boolean) =>
  event("tool.send", {
    callId,
    runId: "r",
    agentId: "a",
    arguments: { amount: 5 },
    approvedByPerson: byPerson,
  });

test("an action has its values, its result and if a person approved it", () => {
  const actions = actionsIn([
    event("tool.finish", { callId: "1", status: "finished" }),
    send("1", true),
    send("2", false),
  ]);
  expect(actions[0]).toMatchObject({ values: "amount: 5", byPerson: true, result: "Done" });
  expect(actions[1]).toMatchObject({ byPerson: false, result: "No answer yet" });
});

test("the changes leave out actions and approvals, which have their own part", () => {
  const events = [send("1", true), event("approval.approved", {}), event("agent.publish", {})];
  expect(changesIn(events).map((one) => one.action)).toEqual(["agent.publish"]);
});
