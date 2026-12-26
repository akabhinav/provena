"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { Chat } from "@/features/chat/chat";
import { DraftNote } from "@/features/chat/draft-note";
import { Select } from "@/components/ui/form";
import { Loading } from "@/components/ui/parts";
import type { AgentView } from "@/lib/types";
import { useRead } from "@/lib/use-api";

/** A talk with the live version, or with the draft that nobody has published yet. */
export default function TryPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const view = useRead<AgentView>("studio", `agents/${agentId}`);
  const deployment = view.data?.deployment;
  const [chosen, setChosen] = useState<"live" | "draft">();
  // A new version needs a moment to reach the servers that run it.
  const isSent = useRead<boolean>("studio", `agents/${agentId}/deployment/sent`, {
    when: !!deployment,
    every: 1_000,
    until: (isSent) => isSent,
  }).data;
  if (!view.data) return <Loading error={view.error} />;
  const isDraft = !deployment || chosen === "draft";
  const problem = view.data.problems[0]?.message;
  return (
    <div className="mx-auto max-w-2xl p-6">
      {deployment && (
        <Select
          aria-label="Talk with"
          className="mb-6 w-auto"
          value={isDraft ? "draft" : "live"}
          onChange={(event) => setChosen(event.target.value as "live" | "draft")}
        >
          <option value="live">Version {deployment.liveVersion}, which is live</option>
          <option value="draft">The draft</option>
        </Select>
      )}
      <Chat key={String(isDraft)} agentId={agentId} isDraft={isDraft} isReady={isDraft ? !problem : !!isSent}>
        {isDraft ? (
          <DraftNote problem={problem} />
        ) : (
          <p className="py-10 text-center text-muted">
            {isSent ? "Give it a task, as a colleague would." : "The version is on its way to the servers"}
          </p>
        )}
      </Chat>
    </div>
  );
}
