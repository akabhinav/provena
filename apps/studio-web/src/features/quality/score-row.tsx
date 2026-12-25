import type { ReactNode } from "react";
import { gradeOf, nameOf, points, STANDARD } from "./metrics";
import { Badge } from "@/components/ui/parts";
import type { MetricScore } from "@/lib/types";

/** One metric: its name, a bar from 0 to 100, the goal as a line, and the reason in words. */
export function ScoreRow({ score, note }: { score: MetricScore; note?: ReactNode }) {
  const grade = gradeOf(score);
  const value = points(score.score);
  const goal = score.minScore === null ? null : points(score.minScore);
  return (
    <li className="py-3">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        <span className="font-medium" title={STANDARD[score.metric]?.text}>
          {nameOf(score.metric)}
        </span>
        <Badge tone={grade.tone}>{grade.text}</Badge>
        <span className="ml-auto text-base font-semibold tabular-nums">
          {value}
          <span className="text-xs font-normal text-muted"> of 100{goal !== null && `, goal ${goal}`}</span>
        </span>
      </div>
      <div className="relative mt-1.5 h-2 rounded-full bg-sunken" aria-hidden>
        <div className="h-2 rounded-full bg-[var(--series)]" style={{ width: `${value}%` }} />
        {goal !== null && (
          <div className="absolute -top-1 h-4 w-0.5 bg-ink" style={{ left: `calc(${goal}% - 1px)` }} />
        )}
      </div>
      <p className="mt-1.5 text-xs text-muted">
        {note && <span className="font-medium">{note}: </span>}
        {score.reason}
      </p>
    </li>
  );
}
