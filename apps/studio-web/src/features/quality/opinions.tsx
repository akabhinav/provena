import type { Opinion, RunOpinions } from "./live-types";
import { Thumbs } from "./thumbs";
import { useRead } from "@/lib/use-api";

/** What people think of one run, with the way to say it yourself. */
export function Opinions({ runId }: { runId: string }) {
  const opinions = useRead<RunOpinions>("runtime", `runs/${runId}/opinions`).data;
  if (!opinions) return null;
  const said = opinions.thumbs.filter((thumb) => thumb.comment);
  return (
    <section className="space-y-2">
      <Thumbs runId={runId} isOver />
      {opinions.review && <Line opinion={opinions.review} verb="checked it" />}
      {said.map((thumb) => (
        <Line key={thumb.userId} opinion={thumb} verb="used it" />
      ))}
    </section>
  );
}

function Line({ opinion, verb }: { opinion: Opinion; verb: string }) {
  return (
    <p className="text-sm">
      <span className="font-medium">{opinion.name}</span> {verb}: {opinion.isGood ? "good" : "not good"}
      {opinion.comment && `. ${opinion.comment}`}
    </p>
  );
}
