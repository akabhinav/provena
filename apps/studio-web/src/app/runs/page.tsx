"use client";

import { useState } from "react";
import { RunList } from "@/features/runs/run-list";
import { RunsChart } from "@/features/runs/runs-chart";
import { Select } from "@/components/ui/form";
import { Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import type { AgentStats, AgentSummary, RunStatus, RunSummary } from "@/lib/types";
import { money, STATUS_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function MonitorPage() {
  const [days, setDays] = useState(14);
  const [agentId, setAgentId] = useState("");
  const [status, setStatus] = useState("");
  const agents = useRead<AgentSummary[]>("studio", "agents").data ?? [];
  const stats = useRead<AgentStats[]>("runtime", `stats?days=${days}`, { every: 30_000 });
  const filter = new URLSearchParams({ ...(agentId && { agentId }), ...(status && { status }), limit: "50" });
  const runs = useRead<RunSummary[]>("runtime", `runs?${filter}`, { every: 5_000 });
  const rows = (stats.data ?? []).filter((row) => !agentId || row.agentId === agentId);
  return (
    <div className="mx-auto max-w-5xl p-6 lg:p-8">
      <PageHead title="Monitor">
        <Select aria-label="Agent" value={agentId} onChange={(event) => setAgentId(event.target.value)}>
          <option value="">All agents</option>
          {agents.map((agent) => (
            <option key={agent.agentId} value={agent.agentId}>
              {agent.name}
            </option>
          ))}
        </Select>
        <Select aria-label="Time" value={days} onChange={(event) => setDays(Number(event.target.value))}>
          <option value={7}>7 days</option>
          <option value={14}>14 days</option>
          <option value={30}>30 days</option>
        </Select>
      </PageHead>
      {!stats.data ? <Loading error={stats.error} /> : <Numbers rows={rows} />}
      <Card className="my-6 p-4">
        <RunsChart stats={rows} days={days} />
      </Card>
      <div className="mb-3 flex items-center justify-between">
        <h2 className="text-base font-semibold">Runs</h2>
        <Select
          aria-label="State"
          className="w-44"
          value={status}
          onChange={(event) => setStatus(event.target.value)}
        >
          <option value="">Every state</option>
          {(Object.keys(STATUS_WORDS) as RunStatus[]).map((key) => (
            <option key={key} value={key}>
              {STATUS_WORDS[key].text}
            </option>
          ))}
        </Select>
      </div>
      {!runs.data && <Loading error={runs.error} />}
      {runs.data?.length === 0 && (
        <Empty title="No runs match">Change the filter, or try out an agent.</Empty>
      )}
      {!!runs.data?.length && <RunList runs={runs.data} />}
    </div>
  );
}

function Numbers({ rows }: { rows: AgentStats[] }) {
  const runs = rows.reduce((sum, row) => sum + row.runs, 0);
  const finished = rows.reduce((sum, row) => sum + row.finished, 0);
  const failed = rows.reduce((sum, row) => sum + row.failed, 0);
  const seconds = rows.reduce((sum, row) => sum + row.seconds * row.runs, 0);
  const costs = new Map<string, number>();
  for (const row of rows) costs.set(row.currency, (costs.get(row.currency) ?? 0) + row.cost);
  const cost = [...costs].map(([currency, amount]) => money(amount, currency)).join(" + ");
  const over = finished + failed;
  const tiles = [
    { label: "Runs", value: runs.toLocaleString("en-IN") },
    { label: "Finished well", value: over ? `${Math.round((finished / over) * 100)}%` : "No data" },
    { label: "Cost of models", value: cost || "No data" },
    { label: "Average time", value: runs ? `${(seconds / runs).toFixed(1)} s` : "No data" },
  ];
  return (
    <dl className="grid grid-cols-2 gap-px overflow-hidden rounded-lg border border-line bg-line lg:grid-cols-4">
      {tiles.map((tile) => (
        <div key={tile.label} className="bg-surface px-4 py-3">
          <dt className="text-xs text-muted">{tile.label}</dt>
          <dd className="mt-0.5 text-xl font-semibold">{tile.value}</dd>
        </div>
      ))}
    </dl>
  );
}
