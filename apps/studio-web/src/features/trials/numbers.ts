import type { TrialCase } from "./types";

export interface TrialNumbers {
  all: number;
  over: number;
  compared: number;
  same: number;
  agentBetter: number;
  alone: number;
  cost: number;
  seconds: number;
}

const OVER = ["FINISHED", "FAILED", "STOPPED"];

/** Counts how a trial went. An agent that would ask a person first has not worked alone. */
export function numbersOf(cases: TrialCase[]): TrialNumbers {
  const over = cases.filter((one) => OVER.includes(one.run.status));
  const finished = cases.filter((one) => one.run.status === "FINISHED");
  const seconds = over.map((one) => secondsOf(one.run.createdAt, one.run.finishedAt));
  return {
    all: cases.length,
    over: over.length,
    compared: cases.filter((one) => one.verdict).length,
    same: cases.filter((one) => one.verdict === "SAME").length,
    agentBetter: cases.filter((one) => one.verdict === "AGENT_BETTER").length,
    alone: finished.filter((one) => one.actions.every((action) => !action.wouldAsk)).length,
    cost: over.reduce((sum, one) => sum + one.run.cost, 0),
    seconds: seconds.reduce((sum, value) => sum + value, 0) / (seconds.length || 1),
  };
}

/** A case is settled when its run is over and, if it gave an answer, the judge has compared it. */
export function isSettled(one: TrialCase, now = Date.now()): boolean {
  if (one.verdict || one.run.status === "FAILED" || one.run.status === "STOPPED") return true;
  // The judge may be out of reach. After a while a person compares, and the page stops waiting.
  return !!one.run.finishedAt && now - new Date(one.run.finishedAt).getTime() > 5 * 60_000;
}

function secondsOf(from: string, to: string | null): number {
  return to ? (new Date(to).getTime() - new Date(from).getTime()) / 1000 : 0;
}
