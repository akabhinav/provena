import type { Tool } from "@/lib/types";
import { RISK_WORDS } from "@/lib/words";

/** Finds the tools of one app that have every word somewhere: in the app, the name, the text or the risk. */
export function findTools(tools: Tool[], appName: string, search: string): Tool[] {
  const words = search.toLowerCase().split(/\s+/).filter(Boolean);
  return tools.filter((tool) => {
    const text = `${appName} ${tool.name} ${tool.description} ${RISK_WORDS[tool.risk]}`.toLowerCase();
    return words.every((word) => text.includes(word));
  });
}

/** Says what is inside a folded app, and never hides that some of its tools move money. */
export function summaryOf(tools: Tool[]): string {
  const money = tools.filter((tool) => tool.risk === "money").length;
  const count = tools.length === 1 ? "1 tool" : `${tools.length} tools`;
  return money === 0 ? count : `${count}, ${money} ${money === 1 ? "moves" : "move"} money`;
}
