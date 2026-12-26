import Link from "next/link";
import { Thumbs } from "@/features/quality/thumbs";
import { StatusBadge } from "@/features/runs/run-list";
import { isOver, useLiveRun } from "@/lib/use-live-run";

/** What a person said and what the agent answered. While it works, it shows its last step. */
export function Exchange({ runId, text }: { runId: string; text: string }) {
  const { data, draft } = useLiveRun(runId);
  const last = data?.steps.at(-1);
  return (
    <div className="space-y-3" aria-live="polite">
      <p className="ml-auto w-fit max-w-[85%] rounded-lg bg-accent-soft px-3 py-2 whitespace-pre-wrap">
        {text}
      </p>
      <div className="max-w-[90%]">
        <Answer text={data?.answer ?? draft} instead={data?.run.reason ?? last?.title} />
        <div className="mt-2 flex items-center gap-3">
          {data && <StatusBadge status={data.run.status} />}
          <Link
            href={data?.run.status === "WAITING" ? "/approvals" : `/runs/${runId}`}
            className="text-xs text-muted hover:underline"
          >
            {data?.run.status === "WAITING" ? "Decide now" : "See every step"}
          </Link>
        </div>
        <Thumbs runId={runId} isOver={isOver(data)} />
      </div>
    </div>
  );
}

function Answer({ text, instead = "Starting" }: { text?: string | null; instead?: string | null }) {
  return text ? <p className="whitespace-pre-wrap">{text}</p> : <p className="text-muted">{instead}</p>;
}
