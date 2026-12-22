import { expect, test } from "vitest";
import { applyChanges } from "./edit";
import { addStep, readValue, removeStep, renameStep, valuesFor } from "./steps";
import type { AgentSpec, SpecChange, Step } from "@/lib/types";

const STEPS: Step[] = [
  { id: "read", kind: "tool", next: "write", on_failure: "stop" },
  { id: "write", kind: "model", prompt: "Say {{steps.read.name}} and {{ steps.read_all.x }}", next: "stop" },
  { id: "stop", kind: "end", answer: "{{steps.read.name}}" },
];

function after(steps: Step[], changes: SpecChange[]): Step[] {
  return applyChanges({ steps } as AgentSpec, changes).steps ?? [];
}

test("a new step stands between a step and the one behind it", () => {
  const steps = after(STEPS, addStep(STEPS, "wait", 0));
  expect(steps[0]?.next).toBe("step_4");
  expect(steps[3]).toMatchObject({ id: "step_4", kind: "wait", next: "write" });
});

test("a new end never cuts off a way that already leads somewhere", () => {
  expect(after(STEPS, addStep(STEPS, "end", 0))[0]?.next).toBe("write");
});

test("a new name changes every line and value, but not a longer name that starts the same", () => {
  const steps = after(STEPS, renameStep(STEPS, 0, "load"));
  expect(steps[0]?.id).toBe("load");
  expect(steps[1]?.prompt).toBe("Say {{steps.load.name}} and {{ steps.read_all.x }}");
  expect(steps[2]?.answer).toBe("{{steps.load.name}}");
  expect(after(steps, renameStep(steps, 2, "done"))[0]?.on_failure).toBe("done");
});

test("without a step, the steps around it are joined", () => {
  const steps = after(STEPS, removeStep(STEPS, 1));
  expect(steps.map((step) => step.id)).toEqual(["read", "stop"]);
  expect(steps[0]?.next).toBe("stop");
});

test("a step is offered only what stands before it", () => {
  expect(valuesFor(STEPS, 1)).toEqual(["input.field", "steps.read.field", "steps.read.error"]);
  expect(valuesFor(STEPS, 0)).toEqual(["input.field"]);
});

test("numbers stay numbers, and places stay text", () => {
  expect(readValue("20", "number")).toBe(20);
  expect(readValue("{{input.amount}}", "number")).toBe("{{input.amount}}");
  expect(readValue("true", "boolean")).toBe(true);
  expect(readValue("20", "string")).toBe("20");
});
