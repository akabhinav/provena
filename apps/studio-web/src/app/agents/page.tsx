"use client";

import Link from "next/link";
import { useState } from "react";
import { Plus } from "lucide-react";
import { LiveBadge } from "@/features/agents/agent-head";
import { Input } from "@/components/ui/form";
import { Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import type { AgentSummary } from "@/lib/types";
import { ago, TYPE_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function AgentsPage() {
  const [wanted, setWanted] = useState("");
  const agents = useRead<AgentSummary[]>("studio", "agents");
  const shown = (agents.data ?? []).filter((agent) =>
    agent.name.toLowerCase().includes(wanted.toLowerCase()),
  );
  return (
    <div className="mx-auto max-w-5xl p-6 lg:p-8">
      <PageHead title="Agents">
        <Input
          type="search"
          aria-label="Find an agent"
          placeholder="Find"
          className="w-44"
          value={wanted}
          onChange={(event) => setWanted(event.target.value)}
        />
        <Link
          href="/agents/new"
          className="inline-flex h-9 items-center gap-1.5 rounded-md bg-accent px-3.5 font-medium text-accent-ink hover:opacity-90"
        >
          <Plus className="size-4" aria-hidden /> New agent
        </Link>
      </PageHead>
      {!agents.data && <Loading error={agents.error} />}
      {agents.data?.length === 0 && (
        <Empty title="No agents yet">Say what an agent should do, or start from an example.</Empty>
      )}
      {shown.length > 0 && (
        <Card>
          <ul className="divide-y divide-line">
            {shown.map((agent) => (
              <li key={agent.agentId}>
                <Link
                  href={`/agents/${agent.agentId}`}
                  className="flex items-center gap-4 px-4 py-3 hover:bg-sunken"
                >
                  <span className="min-w-0 flex-1">
                    <span className="block truncate font-medium">{agent.name}</span>
                    <span className="text-xs text-muted">{TYPE_WORDS[agent.type]?.title}</span>
                  </span>
                  <LiveBadge
                    deployment={
                      agent.liveVersion === null
                        ? null
                        : {
                            liveVersion: agent.liveVersion,
                            mode: agent.mode ?? "suggest",
                            isPaused: agent.isPaused,
                          }
                    }
                  />
                  <span className="hidden w-28 text-right text-xs text-muted sm:block">
                    {ago(agent.updatedAt)}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </Card>
      )}
    </div>
  );
}
