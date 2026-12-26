"use client";

import Link from "next/link";
import { Plus } from "lucide-react";
import { BusyAgents } from "@/features/home/busy-agents";
import { FirstSteps } from "@/features/home/first-steps";
import { needsOf, summaryOf } from "@/features/home/needs";
import { NeedsList } from "@/features/home/needs-list";
import { StartBox } from "@/features/home/start-box";
import { Head, Week } from "@/features/home/week";
import type { QualityAlert } from "@/features/quality/live-types";
import { RunList } from "@/features/runs/run-list";
import type { AgentValue } from "@/features/value/types";
import { Loading } from "@/components/ui/parts";
import type { Me } from "@/lib/me";
import type { AgentSummary, Approval, RunSummary } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function HomePage() {
  const me = useRead<Me>("studio", "me").data;
  const roles = me?.roles ?? [];
  const mayBuild = roles.includes("builder") || roles.includes("admin");
  const agents = useRead<AgentSummary[]>("studio", "agents");
  const values = useWeek(mayBuild || roles.includes("manager"));
  const isNew = agents.data?.length === 0;
  return (
    <div className="mx-auto max-w-5xl space-y-10 p-6 lg:px-8 lg:py-12">
      <Hello me={me} agents={agents.data ?? []} />
      {mayBuild && <StartBox />}
      {isNew && <FirstSteps />}
      <Week values={values} />
      {!isNew && <Work agents={agents} values={values} />}
    </div>
  );
}

/** What each agent did in seven days, or nothing while it loads. Some people may not see it. */
function useWeek(maySee: boolean): AgentValue[] | undefined {
  const values = useRead<AgentValue[]>("runtime", "value?days=7", { when: maySee });
  return values.isLoading ? undefined : (values.data ?? []);
}

/** The greeting, how things are in one sentence, and what waits for this person. */
function Hello({ me, agents }: { me?: Me; agents: AgentSummary[] }) {
  const approvals = useRead<Approval[]>("runtime", "approvals", { every: 10_000 }).data;
  const alerts = useRead<QualityAlert[]>("runtime", "quality-alerts", { every: 15_000 }).data;
  const needs = needsOf({ approvals: approvals ?? [], alerts: alerts ?? [], agents }, me?.roles ?? []);
  const others = (approvals ?? []).filter((approval) => !me?.roles.includes(approval.approverRole)).length;
  return (
    <>
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">
            {me ? `Hello, ${me.name.split(" ")[0]}` : "Hello"}
          </h1>
          <p className="mt-1 text-base text-muted">
            {me && approvals && alerts ? summaryOf(needs.length, others) : " "}
          </p>
        </div>
        <Link
          href="/agents/new"
          className="inline-flex h-9 items-center gap-1.5 rounded-md border border-line bg-surface px-3.5 font-medium hover:bg-sunken"
        >
          <Plus className="size-4" aria-hidden /> New agent
        </Link>
      </header>
      <NeedsList needs={needs} />
    </>
  );
}

interface WorkProps {
  agents: { data?: AgentSummary[]; error: Error | null };
  /** Missing while they load, so that the agents do not change places before your eyes. */
  values?: AgentValue[];
}

/** What the agents did last, beside the agents that do the most. */
function Work({ agents, values }: WorkProps) {
  const runs = useRead<RunSummary[]>("runtime", "runs?limit=6", { every: 5_000 });
  return (
    <div className="grid items-start gap-x-8 gap-y-10 grid-cols-1 lg:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
      <section>
        <Head title="Latest work" href="/runs" link="See all" />
        {!runs.data && <Loading error={runs.error} />}
        {runs.data?.length === 0 && <p className="text-muted">No agent has worked yet.</p>}
        {!!runs.data?.length && <RunList runs={runs.data} short />}
      </section>
      {agents.data && values ? (
        <BusyAgents agents={agents.data} values={values} />
      ) : (
        <Loading error={agents.error} />
      )}
    </div>
  );
}
