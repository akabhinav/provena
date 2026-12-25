import { ScoreRow } from "./score-row";
import type { MetricScore } from "@/lib/types";
import { useRead } from "@/lib/use-api";

/** What the judge measured in one run. Most real runs are not measured, and then this is empty. */
export function RunScores({ runId }: { runId: string }) {
  const scores = useRead<MetricScore[]>("runtime", `runs/${runId}/scores`).data ?? [];
  if (scores.length === 0) return null;
  return (
    <section>
      <h2 className="font-semibold">How well it went</h2>
      <ul className="divide-y divide-line">
        {scores.map((score) => (
          <ScoreRow key={score.metric} score={score} />
        ))}
      </ul>
    </section>
  );
}
