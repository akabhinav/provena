import Link from "next/link";
import { TrendingDown } from "lucide-react";
import type { QualityAlert } from "./live-types";
import { nameOf, points } from "./metrics";
import { useRead } from "@/lib/use-api";
import { ago } from "@/lib/words";

/** Agents that got worse in real work. Without an agent, all of them. */
export function QualityAlerts({ agentId }: { agentId?: string }) {
  const open = useRead<QualityAlert[]>("runtime", "quality-alerts", { every: 15_000 }).data ?? [];
  const alerts = open.filter((alert) => agentId === undefined || alert.agentId === agentId);
  if (alerts.length === 0) return null;
  return (
    <ul className="space-y-2">
      {alerts.map((alert) => (
        <li key={alert.alertId}>
          <Link
            href={`/agents/${alert.agentId}/quality/real-runs`}
            className="flex items-start gap-3 rounded-lg bg-bad-soft px-4 py-3 text-bad hover:opacity-90"
          >
            <TrendingDown className="mt-0.5 size-5 shrink-0" aria-hidden />
            <span>
              <span className="block font-medium">{alert.agentName} got worse</span>
              {nameOf(alert.metric)} fell to {points(alert.average)} of 100, {ago(alert.startedAt)}. You asked
              to know below {points(alert.alertBelow)}.
            </span>
          </Link>
        </li>
      ))}
    </ul>
  );
}
