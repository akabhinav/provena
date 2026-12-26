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

test("every line of a larger workflow points down, also when branches join again", () => {
  const spec: AgentSpec = {
    id: "w",
    name: "W",
    type: "workflow",
    role: "r",
    model: { tier: "fast" },
    limits: LIMITS,
    tools: [{ name: "x.read", autonomy: "act" }],
    steps: [
      { id: "all", kind: "together", calls: [], next: "wait", on_failure: "done" },
      { id: "wait", kind: "wait", minutes: 2880, next: "done" },
      { id: "done", kind: "end" },
    ],
  };
  const { nodes, edges } = toGraph(spec, []);
  const y = (id: string) => nodes.find((node) => node.id === id)?.position.y ?? 0;
  for (const edge of edges) expect(y(edge.target)).toBeGreaterThan(y(edge.source));
  expect(edges.map((edge) => edge.label)).toContain("If it fails");
  expect(nodes.find((node) => node.id === "steps/1")?.data.text).toBe("2 days");
  expect(nodes.map((node) => node.id)).toEqual(expect.arrayContaining(["finish", "tools/0"]));
});

test("a line to a later step does not run behind another step", () => {
  const spec: AgentSpec = {
    id: "w",
    name: "W",
    type: "workflow",
    role: "r",
    model: { tier: "fast" },
    limits: LIMITS,
    steps: [
      { id: "check", kind: "decision", next: "act", otherwise: "usual" },
      { id: "act", kind: "tool", next: "done", on_failure: "broken" },
      { id: "usual", kind: "end" },
      { id: "done", kind: "end" },
      { id: "broken", kind: "end" },
    ],
  };
  const x = toGraph(spec, []).nodes.map((node) => node.position.x);
  expect(x[1]).toBe(x[0]);
  expect(x[3]).toBe(x[0]);
  expect(x[4]).toBeGreaterThan(x[1] ?? 0);
  expect(x[2]).toBeGreaterThan(x[4] ?? 0);
});

test("the way back of a repeat is drawn, but does not push the steps down", () => {
  const spec: AgentSpec = {
    id: "w",
    name: "W",
    type: "workflow",
    role: "r",
    model: { tier: "fast" },
    limits: LIMITS,
    memory: { kinds: ["facts"], shared: true },
    steps: [
      { id: "write", kind: "model", next: "again" },
      { id: "again", kind: "repeat", back_to: "write", next: "done", otherwise: "done" },
      { id: "done", kind: "end" },
    ],
  };
  const graph = toGraph(spec, []);
  expect(graph.edges.map((edge) => [edge.source, edge.target, edge.label])).toEqual([
    ["steps/0", "steps/1", undefined],
    ["steps/1", "steps/2", "Good"],
    ["steps/1", "steps/2", "After the last round"],
    ["steps/1", "steps/0", "Again"],
  ]);
  const heights = graph.nodes.slice(0, 3).map((node) => node.position.y);
  expect(heights).toEqual([...heights].sort((one, other) => one - other));
  expect(graph.nodes.find((node) => node.id === "memory")?.data.text).toBe("facts, shared");
  expect(partOf("/memory/kinds")).toBe("memory");
  expect(partOf("/skills/1/text")).toBe("skills/1");
});
