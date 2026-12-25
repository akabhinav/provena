import Link from "next/link";
import type { ToFix } from "./summary";
import { Badge, Card } from "@/components/ui/parts";

const MOST_REASONS = 3;

/** What went wrong in the tests, in the words of the checks and of the judge. */
export function FixList({ agentId, items }: { agentId: string; items: ToFix[] }) {
  return (
    <Card>
      <ul className="divide-y divide-line">
        {items.map((item) => (
          <li key={item.caseId} className="px-4 py-3">
            <div className="flex flex-wrap items-center gap-2">
              <span className="min-w-0 flex-1 font-medium break-words">{item.title}</span>
              {item.isCritical && <Badge tone="bad">Must always work</Badge>}
            </div>
            <ul className="mt-1 space-y-0.5 text-muted">
              {item.reasons.slice(0, MOST_REASONS).map((reason) => (
                <li key={reason}>{reason}</li>
              ))}
              {item.reasons.length > MOST_REASONS && <li>and {item.reasons.length - MOST_REASONS} more</li>}
            </ul>
            <p className="mt-1.5 flex gap-4 text-xs">
              {item.runId && (
                <Link className="text-accent underline" href={`/runs/${item.runId}`}>
                  See what it did
                </Link>
              )}
              <Link className="text-accent underline" href={`/agents/${agentId}`}>
                Change the agent
              </Link>
            </p>
          </li>
        ))}
      </ul>
    </Card>
  );
}
