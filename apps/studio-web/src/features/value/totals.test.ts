import { expect, test } from "vitest";
import { totalsOf } from "./totals";
import type { AgentValue } from "./types";

function agent(currency: string, saved: AgentValue["saved"]): AgentValue {
  const work = {
    agentId: "a",
    agentName: "A",
    cases: 5,
    failed: 0,
    approvals: 1,
    modelCost: 10,
    currency,
  };
  return { work, byHand: null, saved };
}

test("an agent without numbers counts its cases and cost, but saves nothing", () => {
  const totals = totalsOf([agent("INR", { hours: 2, money: 500 }), agent("INR", null)]);
  expect(totals).toMatchObject({ hours: 2, saved: "₹500.00", cost: "₹20.00", cases: 10, counted: 1 });
});

test("money in two currencies is not mixed", () => {
  const totals = totalsOf([agent("INR", { hours: 1, money: 500 }), agent("USD", { hours: 1, money: 20 })]);
  expect(totals.saved).toBe("₹500.00 + $20.00");
  expect(totalsOf([agent("INR", null)]).saved).toBe("Not known yet");
});
