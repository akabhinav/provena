import Link from "next/link";
import { useRead } from "@/lib/use-api";

interface Turn {
  runId: string;
  input: string;
  answer: string | null;
}

/** What was said before in the same talk. A single task has nothing to show. */
export function EarlierTurns({ runId }: { runId: string }) {
  const turns = useRead<Turn[]>("runtime", `runs/${runId}/earlier-turns`).data ?? [];
  if (turns.length === 0) return null;
  return (
    <section>
      <h2 className="mb-2 font-semibold">Said before</h2>
      <ol className="space-y-2">
        {turns.map((turn) => (
          <li key={turn.runId} className="space-y-1.5">
            <p className="ml-auto w-fit max-w-[85%] rounded-lg bg-accent-soft px-3 py-1.5 break-words whitespace-pre-wrap">
              {turn.input}
            </p>
            <p className="w-fit max-w-[90%] rounded-lg bg-sunken px-3 py-1.5 break-words whitespace-pre-wrap">
              {turn.answer ?? "No answer"}
              <Link className="mt-0.5 block text-xs text-muted underline" href={`/runs/${turn.runId}`}>
                Every step
              </Link>
            </p>
          </li>
        ))}
      </ol>
    </section>
  );
}
