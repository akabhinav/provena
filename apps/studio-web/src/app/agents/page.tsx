"use client";

import Link from "next/link";
import { Suspense, useState } from "react";
import { useSearchParams } from "next/navigation";
import { Plus } from "lucide-react";
import { LiveBadge } from "@/features/agents/agent-head";
import { NewAgent } from "@/features/agents/new-agent";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import type { AgentSummary } from "@/lib/types";
import { ago, TYPE_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function AgentsPage() {
  return (
    <Suspense>
      <Agents />
    </Suspense>
  );
}

function Agents() {
  const asked = useSearchParams().get("new") !== null;
  const [isNew, setNew] = useState(asked);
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
        <Button look="main" onClick={() => setNew(true)}>
          <Plus className="size-4" aria-hidden /> New agent
        </Button>
      </PageHead>
      {!agents.data && <Loading error={agents.error} />}
      {agents.data?.length === 0 && (
        <Empty title="No agents yet">Start from an example. It comes with its first tests.</Empty>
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
      <NewAgent isOpen={isNew} onClose={() => setNew(false)} />
    </div>
  );
}
