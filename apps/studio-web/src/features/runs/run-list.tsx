import Link from "next/link";
import { Badge, Card } from "@/components/ui/parts";
import type { RunSummary } from "@/lib/types";
import { ago, money, STATUS_WORDS, versionWords } from "@/lib/words";

export function StatusBadge({ status }: { status: RunSummary["status"] }) {
  const { text, tone } = STATUS_WORDS[status];
  return <Badge tone={tone}>{text}</Badge>;
}

export function RunList({ runs }: { runs: RunSummary[] }) {
  return (
    <Card>
      <ul className="divide-y divide-line">
        {runs.map((run) => (
          <li key={run.runId}>
            <Link href={`/runs/${run.runId}`} className="flex items-center gap-4 px-4 py-2.5 hover:bg-sunken">
              <span className="min-w-0 flex-1">
                <span className="block truncate">{run.title}</span>
                <span className="block truncate text-xs text-muted">
                  {run.agentName}, {versionWords(run.version)}
                </span>
              </span>
              <StatusBadge status={run.status} />
              <span className="hidden w-20 text-right text-xs tabular-nums sm:block">
                {money(run.cost, run.currency)}
              </span>
              <span className="hidden w-24 text-right text-xs text-muted md:block">{ago(run.createdAt)}</span>
            </Link>
          </li>
        ))}
      </ul>
    </Card>
  );
}
