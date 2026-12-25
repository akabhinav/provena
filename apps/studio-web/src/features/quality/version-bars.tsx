import Link from "next/link";
import type { AgentVersion } from "@/lib/types";

const MOST_VERSIONS = 8;

/** The share of good test runs for each version, so people see if the agent gets better. */
export function VersionBars({ agentId, versions }: { agentId: string; versions: AgentVersion[] }) {
  const shown = versions
    .filter((version) => version.score !== null)
    .slice(0, MOST_VERSIONS)
    .reverse();
  return (
    <ol className="flex items-end gap-2 overflow-x-auto pt-1">
      {shown.map((version, index) => {
        const share = Math.round((version.score ?? 0) * 100);
        const number = version.bundle.version;
        const before = shown[index - 1]?.bundle.version;
        return (
          <li key={number} className="w-16 shrink-0 text-center" title={version.note}>
            <span className="text-sm font-semibold tabular-nums">{share}%</span>
            <span className="mt-1 flex h-20 items-end justify-center border-b border-line" aria-hidden>
              <span
                className="w-6 rounded-t bg-[var(--series)]"
                style={{ height: `${Math.max(share, 2)}%` }}
              />
            </span>
            {before === undefined ? (
              <span className="text-xs text-muted">Version {number}</span>
            ) : (
              <Link
                className="text-xs text-accent underline"
                href={`/agents/${agentId}/quality/compare?before=${before}&after=${number}`}
              >
                Version {number}
              </Link>
            )}
          </li>
        );
      })}
    </ol>
  );
}
