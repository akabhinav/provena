"use client";

import { useParams } from "next/navigation";
import { Builder } from "@/features/builder/builder";
import type { AgentView } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function DesignPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const view = useRead<AgentView>("studio", `agents/${agentId}`).data;
  // The builder keeps its own copy from here on, so later reads never replace what a person types.
  return view ? <Builder key={agentId} view={view} /> : null;
}
