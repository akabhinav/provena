"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { Send } from "lucide-react";
import { Thumbs } from "@/features/quality/thumbs";
import { StatusBadge } from "@/features/runs/run-list";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { AgentView } from "@/lib/types";
import { useChange, useRead } from "@/lib/use-api";
import { isOver, useLiveRun } from "@/lib/use-live-run";

/** A talk with the live version. Every message is a normal run, so it has all checks and limits. */
export default function TryPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const deployment = useRead<AgentView>("studio", `agents/${agentId}`).data?.deployment;
  // A new version needs a moment to reach the servers that run it.
  const isReady = useRead<boolean>("studio", `agents/${agentId}/deployment/sent`, {
    when: !!deployment,
    every: 1_000,
    until: (isSent) => isSent,
  }).data;
  const [conversationId] = useState(() => crypto.randomUUID());
  const [sent, setSent] = useState<{ runId: string; text: string }[]>([]);
  const [text, setText] = useState("");
  const send = useChange(
    async (input: string) => ({
      input,
      ...(await api.post<{ runId: string }>("runtime", "runs", { agentId, input, conversationId })),
    }),
    {
      then: ({ runId, input }) => {
        setSent((before) => [...before, { runId, text: input }]);
        setText("");
      },
    },
  );
  const submit = () => {
    if (!text.trim() || send.isPending || !isReady) return;
    send.mutate(text.trim());
  };
  if (!deployment) {
    return (
      <div className="mx-auto max-w-2xl p-8">
        <Note>Publish a version first. Then you can talk to it here.</Note>
      </div>
    );
  }
  return (
    <div className="mx-auto flex max-w-2xl flex-col gap-6 p-6">
      {sent.length === 0 && (
        <p className="py-10 text-center text-muted">
          {isReady ? "Give it a task, as a colleague would." : "The version is on its way to the servers"}
        </p>
      )}
      {sent.map((message) => (
        <Exchange key={message.runId} {...message} />
      ))}
      <form
        className="sticky bottom-4 rounded-lg border border-line bg-surface p-2 shadow-md"
        onSubmit={(event) => {
          event.preventDefault();
          submit();
        }}
      >
        <Textarea
          aria-label="Task"
          className="min-h-16 border-0"
          value={text}
          placeholder="Check invoice INV-1001"
          onChange={(event) => setText(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Enter" && !event.shiftKey) {
              event.preventDefault();
              submit();
            }
          }}
        />
        <div className="flex justify-end">
          <Button look="main" type="submit" isBusy={send.isPending} disabled={!text.trim() || !isReady}>
            <Send className="size-4" aria-hidden /> Send
          </Button>
        </div>
      </form>
    </div>
  );
}

function Exchange({ runId, text }: { runId: string; text: string }) {
  const { data } = useLiveRun(runId);
  const last = data?.steps.at(-1);
  return (
    <div className="space-y-3" aria-live="polite">
      <p className="ml-auto w-fit max-w-[85%] rounded-lg bg-accent-soft px-3 py-2 whitespace-pre-wrap">
        {text}
      </p>
      <div className="max-w-[90%]">
        {data?.answer ? (
          <p className="whitespace-pre-wrap">{data.answer}</p>
        ) : (
          <p className="text-muted">{data?.run.reason ?? last?.title ?? "Starting"}</p>
        )}
        <div className="mt-2 flex items-center gap-3">
          {data && <StatusBadge status={data.run.status} />}
          <Link
            href={data?.run.status === "WAITING" ? "/approvals" : `/runs/${runId}`}
            className="text-xs text-muted hover:underline"
          >
            {data?.run.status === "WAITING" ? "Decide now" : "See every step"}
          </Link>
        </div>
        <Thumbs runId={runId} isOver={isOver(data)} />
      </div>
    </div>
  );
}
