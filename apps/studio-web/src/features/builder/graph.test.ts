import { expect, test } from "vitest";
import { partOf, toGraph } from "./graph";
import type { AgentSpec } from "@/lib/types";

const LIMITS = { steps: 5, minutes: 5, tokens: 5000, cost: { amount: 1, currency: "INR" } };

test("every part of an agent is in the picture, with its problems", () => {
  const spec: AgentSpec = {
    id: "a",
    name: "Checker",
    type: "task",
    role: "r",
    model: { tier: "fast" },
    tools: [
      { name: "x.read", autonomy: "act" },
      { name: "x.pay", autonomy: "act" },
    ],
    knowledge: ["policies"],
    limits: LIMITS,
  };
  const graph = toGraph(spec, [
    { rule: "money", message: "No limit", path: "/tools/1/acts_alone_up_to", fix: [] },
  ]);
  expect(graph.nodes.map((node) => node.id)).toEqual([
    "start",
    "agent",
    "finish",
    "tools/0",
    "tools/1",
    "knowledge",
  ]);
  expect(graph.nodes.find((node) => node.id === "tools/1")?.data.problems).toBe(1);
  expect(graph.nodes.find((node) => node.id === "tools/0")?.data.problems).toBe(0);
});

test("a workflow with a loop is drawn, and each decision has two ways out", () => {
  const spec: AgentSpec = {
    id: "w",
    name: "W",
    type: "workflow",
    role: "r",
    model: { tier: "fast" },
    limits: LIMITS,
    steps: [
      { id: "read", kind: "tool", next: "check" },
      { id: "check", kind: "decision", next: "read", otherwise: "done" },
      { id: "done", kind: "end" },
    ],
  };
  const graph = toGraph(spec, []);
  expect(graph.edges.map((edge) => [edge.source, edge.target, edge.label])).toEqual([
    ["steps/0", "steps/1", undefined],
    ["steps/1", "steps/0", "Yes"],
    ["steps/1", "steps/2", "No"],
  ]);
});

test("a path leads to the part that a person can click", () => {
  expect(partOf("/tools/2/approver")).toBe("tools/2");
  expect(partOf("/limits/steps")).toBe("finish");
  expect(partOf("/role")).toBe("agent");
  expect(partOf("")).toBe("agent");
});
