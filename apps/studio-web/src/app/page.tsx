"use client";

import Link from "next/link";
import { ArrowRight, Plus, ShieldCheck } from "lucide-react";
import { RunList } from "@/features/runs/run-list";
import { LiveBadge } from "@/features/agents/agent-head";
import { QualityAlerts } from "@/features/quality/quality-alerts";
import { Card, Empty, Loading } from "@/components/ui/parts";
import type { Me } from "@/lib/me";
import type { AgentSummary, Approval, RunSummary } from "@/lib/types";
import { TYPE_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function HomePage() {
  const me = useRead<Me>("studio", "me").data;
  const waiting = useRead<Approval[]>("runtime", "approvals", { every: 10_000 }).data ?? [];
  const agents = useRead<AgentSummary[]>("studio", "agents");
  const runs = useRead<RunSummary[]>("runtime", "runs?limit=8", { every: 5_000 });
  const live = (agents.data ?? []).filter((agent) => agent.liveVersion !== null).slice(0, 6);
  return (
    <div className="mx-auto max-w-5xl space-y-8 p-6 lg:p-8">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <h1 className="text-2xl font-semibold tracking-tight">
          {me ? `Hello, ${me.name.split(" ")[0]}` : "Hello"}
        </h1>
        <Link
          href="/agents?new=1"
          className="inline-flex h-9 items-center gap-1.5 rounded-md bg-accent px-3.5 font-medium text-accent-ink hover:opacity-90"
        >
          <Plus className="size-4" aria-hidden /> New agent
        </Link>
      </header>
      {waiting.length > 0 && (
        <Link
          href="/approvals"
          className="flex items-center gap-3 rounded-lg bg-warn-soft px-4 py-3 font-medium text-warn hover:opacity-90"
        >
          <ShieldCheck className="size-5" aria-hidden />
          {waiting.length === 1
            ? "One action waits for a person"
            : `${waiting.length} actions wait for a person`}
          <ArrowRight className="ml-auto size-4" aria-hidden />
        </Link>
      )}
      <QualityAlerts />
      <section>
        <h2 className="mb-3 text-base font-semibold">Agents at work</h2>
        {!agents.data && <Loading error={agents.error} />}
        {agents.data && live.length === 0 && (
          <Empty title="No agent is live yet">Build one, test it, and publish the version that passes.</Empty>
        )}
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {live.map((agent) => (
            <Link key={agent.agentId} href={`/agents/${agent.agentId}/try`}>
              <Card className="h-full p-4 transition-shadow hover:shadow-md">
                <p className="font-medium">{agent.name}</p>
                <p className="mb-3 text-xs text-muted">{TYPE_WORDS[agent.type]?.text}</p>
                <LiveBadge
                  deployment={{
                    liveVersion: agent.liveVersion ?? 0,
                    mode: agent.mode ?? "suggest",
                    isPaused: agent.isPaused,
                  }}
                />
              </Card>
            </Link>
          ))}
        </div>
      </section>
      <section>
        <h2 className="mb-3 text-base font-semibold">Latest runs</h2>
        {!runs.data && <Loading error={runs.error} />}
        {runs.data?.length === 0 && <Empty title="No runs yet" />}
        {!!runs.data?.length && <RunList runs={runs.data} />}
      </section>
    </div>
  );
}
