"use client";

import { useParams } from "next/navigation";
import type { ReactNode } from "react";
import { AgentHead } from "@/features/agents/agent-head";
import { Loading } from "@/components/ui/parts";
import type { AgentView } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function AgentLayout({ children }: { children: ReactNode }) {
  const { agentId } = useParams<{ agentId: string }>();
  const { data, error } = useRead<AgentView>("studio", `agents/${agentId}`);
  if (!data) {
    return (
      <div className="p-8">
        <Loading error={error} />
      </div>
    );
  }
  return (
    <>
      <AgentHead view={data} />
      {children}
    </>
  );
}
