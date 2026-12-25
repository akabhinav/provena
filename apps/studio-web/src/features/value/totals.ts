import type { AgentValue } from "./types";
import { money } from "@/lib/words";

/** Adds up what the agents saved. Money in two currencies stays two amounts. */
export function totalsOf(values: AgentValue[]) {
  return {
    hours: values.reduce((sum, value) => sum + (value.saved?.hours ?? 0), 0),
    saved: amounts(values, (value) => value.saved?.money),
    cost: amounts(values, (value) => value.work.modelCost),
    cases: values.reduce((sum, value) => sum + value.work.cases, 0),
    counted: values.filter((value) => value.saved).length,
  };
}

function amounts(values: AgentValue[], amountOf: (value: AgentValue) => number | undefined): string {
  const sums = new Map<string, number>();
  for (const value of values) {
    const amount = amountOf(value);
    if (amount === undefined) continue;
    sums.set(value.work.currency, (sums.get(value.work.currency) ?? 0) + amount);
  }
  return [...sums].map(([currency, amount]) => money(amount, currency)).join(" + ") || "Not known yet";
}

export function hours(value: number): string {
  return `${value.toLocaleString("en-IN", { maximumFractionDigits: 1 })} h`;
}

/** Agents that saved the most come first, then the ones that still miss their numbers. */
export function bestFirst(values: AgentValue[]): AgentValue[] {
  return [...values].sort(
    (one, other) =>
      Number(!!other.saved) - Number(!!one.saved) ||
      (other.saved?.money ?? 0) - (one.saved?.money ?? 0) ||
      other.work.cases - one.work.cases,
  );
}
