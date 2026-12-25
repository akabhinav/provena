"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useState } from "react";
import { Plus } from "lucide-react";
import { NewTrial } from "@/features/trials/new-trial";
import type { Trial } from "@/features/trials/types";
import { Button } from "@/components/ui/button";
import { Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import type { AgentView } from "@/lib/types";
import { ago } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function TrialsPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const router = useRouter();
  const [isNew, setNew] = useState(false);
  const trials = useRead<Trial[]>("runtime", `agents/${agentId}/trials`);
  const isPublished = !!useRead<AgentView>("studio", `agents/${agentId}`).data?.deployment;
  return (
    <div className="mx-auto max-w-4xl p-6 lg:p-8">
      <PageHead
        title="Trials on past work"
        text="See what this agent would have done with old cases, next to what people did. Nothing changes in your apps."
      >
        <Button look="main" disabled={!isPublished} onClick={() => setNew(true)}>
          <Plus className="size-4" aria-hidden /> New trial
        </Button>
      </PageHead>
      {!trials.data && <Loading error={trials.error} />}
      {trials.data?.length === 0 && (
        <Empty title="No trials yet">
          {isPublished
            ? "Bring a list of old cases, such as the invoices of last month."
            : "Publish a version first. A trial uses the live version."}
        </Empty>
      )}
      {!!trials.data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {trials.data.map((trial) => (
              <li key={trial.trialId}>
                <Link
                  className="block px-4 py-3 hover:bg-sunken"
                  href={`/agents/${agentId}/trials/${trial.trialId}`}
                >
                  <span className="block font-medium">{trial.name}</span>
                  <span className="block text-xs text-muted">
                    Version {trial.version}, started by {trial.startedBy}, {ago(trial.createdAt)}
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </Card>
      )}
      <NewTrial
        agentId={agentId}
        isOpen={isNew}
        onClose={() => setNew(false)}
        onStarted={(trial) => router.push(`/agents/${agentId}/trials/${trial.trialId}`)}
      />
    </div>
  );
}
