"use client";

import { useParams } from "next/navigation";
import { MetricsForm } from "@/features/quality/metrics-form";
import { Loading } from "@/components/ui/parts";
import type { AgentView } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function MetricsPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const { data, error } = useRead<AgentView>("studio", `agents/${agentId}`);
  return data ? <MetricsForm key={data.revision} view={data} /> : <Loading error={error} />;
}
