"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Pause, Play } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { AgentView, Deployment } from "@/lib/types";
import { useChange } from "@/lib/use-api";

const TABS = [
  { path: "", title: "Design" },
  { path: "/quality", title: "Quality" },
  { path: "/releases", title: "Releases" },
  { path: "/try", title: "Try it" },
  { path: "/memory", title: "Memory" },
  { path: "/channels", title: "Channels" },
];

export function AgentHead({ view }: { view: AgentView }) {
  const base = `/agents/${view.agentId}`;
  const path = usePathname();
  const isHere = (tab: string) => (tab ? path.startsWith(base + tab) : path === base);
  return (
    <header className="bg-surface px-5 pt-4">
      <title>{`${view.draft.name}: ${TABS.findLast((tab) => isHere(tab.path))?.title} | Provena`}</title>
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-lg font-semibold tracking-tight">{view.draft.name}</h1>
        <LiveBadge deployment={view.deployment} />
        <div className="ml-auto">{view.deployment && <PauseButton deployment={view.deployment} />}</div>
      </div>
      <nav aria-label="Agent" className="mt-3 flex gap-5 overflow-x-auto">
        {TABS.map((tab) => (
          <Link
            key={tab.path}
            href={base + tab.path}
            aria-current={isHere(tab.path) ? "page" : undefined}
            className={cn(
              "border-b-2 border-transparent pb-2.5 whitespace-nowrap text-muted hover:text-ink",
              isHere(tab.path) && "border-accent font-medium text-ink",
            )}
          >
            {tab.title}
          </Link>
        ))}
      </nav>
    </header>
  );
}

export function LiveBadge({
  deployment,
}: {
  deployment: Pick<Deployment, "liveVersion" | "mode" | "isPaused"> | null;
}) {
  if (!deployment) return <Badge>Draft</Badge>;
  if (deployment.isPaused) return <Badge tone="bad">Paused</Badge>;
  return deployment.mode === "live" ? (
    <Badge tone="good">Version {deployment.liveVersion} acts</Badge>
  ) : (
    <Badge tone="accent">Version {deployment.liveVersion} suggests</Badge>
  );
}

/** Stops an agent for everybody. New work waits, and running work stops before its next action. */
function PauseButton({ deployment }: { deployment: Deployment }) {
  const { agentId, liveVersion, mode, isPaused } = deployment;
  const change = useChange(
    () => api.put("studio", `agents/${agentId}/deployment`, { liveVersion, mode, isPaused: !isPaused }),
    {
      done: isPaused ? "The agent works again" : "The agent is paused",
      refresh: ["studio"],
    },
  );
  return (
    <Button
      look={isPaused ? "main" : "danger"}
      isBusy={change.isPending}
      onClick={() => change.mutate(undefined)}
    >
      {isPaused ? <Play className="size-4" aria-hidden /> : <Pause className="size-4" aria-hidden />}
      {isPaused ? "Start again" : "Pause"}
    </Button>
  );
}
