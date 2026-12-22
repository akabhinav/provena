import { expect, test } from "vitest";
import { applyChanges } from "./edit";
import type { AgentSpec } from "@/lib/types";

const SPEC: AgentSpec = {
  id: "a",
  name: "A",
  type: "task",
  role: "Checks",
  model: { tier: "fast" },
  tools: [{ name: "x.read", autonomy: "act" }],
  limits: { steps: 5, minutes: 5, tokens: 5000, cost: { amount: 1, currency: "INR" } },
};

test("edits change a copy and never the original", () => {
  const edited = applyChanges(SPEC, [
    { kind: "set", path: "/tools/0/autonomy", value: "suggest" },
    { kind: "add", path: "/tools", value: { name: "x.pay", autonomy: "ask_first" } },
    { kind: "set", path: "/release/min_score", value: 0.95 },
  ]);
  expect(edited.tools?.map((tool) => tool.autonomy)).toEqual(["suggest", "ask_first"]);
  expect(edited.release).toEqual({ min_score: 0.95 });
  expect(SPEC.tools).toHaveLength(1);
  expect(SPEC.tools?.[0]?.autonomy).toBe("act");
});

test("removing from a list closes the gap", () => {
  const edited = applyChanges(SPEC, [{ kind: "remove", path: "/tools/0" }]);
  expect(edited.tools).toEqual([]);
});

test("adding to a list that is not there yet makes it", () => {
  expect(applyChanges(SPEC, [{ kind: "add", path: "/knowledge", value: "policies" }]).knowledge).toEqual([
    "policies",
  ]);
});
