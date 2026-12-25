import { expect, test } from "vitest";
import type { Risk, Tool } from "@/lib/types";
import { findTools, summaryOf } from "./find-tools";

function tool(name: string, description: string, risk: Risk): Tool {
  return {
    name,
    connectionId: "app",
    description,
    inputSchema: {},
    risk,
    returnsOutsideText: false,
    requiredRole: null,
  };
}

const PAY = tool("payments.schedule", "Pays an invoice", "money");
const READ = tool("invoices.get", "Reads one invoice", "read");
const ALL = [PAY, READ];

test("every word must be somewhere, in any order and any case", () => {
  expect(findTools(ALL, "finance", "INVOICE")).toEqual(ALL);
  expect(findTools(ALL, "finance", "invoice pays")).toEqual([PAY]);
  expect(findTools(ALL, "finance", "invoice printer")).toEqual([]);
});

test("the name of the app and the risk count too, and no words find everything", () => {
  expect(findTools(ALL, "finance", "finance moves money")).toEqual([PAY]);
  expect(findTools(ALL, "finance", "  ")).toEqual(ALL);
});

test("a folded app says how many of its tools move money", () => {
  expect(summaryOf(ALL)).toBe("2 tools, 1 moves money");
  expect(summaryOf([PAY, PAY])).toBe("2 tools, 2 move money");
  expect(summaryOf([READ])).toBe("1 tool");
});
