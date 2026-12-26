"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { FlaskConical, Square } from "lucide-react";
import { Conversation } from "@/features/runs/conversation";
import { Opinions } from "@/features/quality/opinions";
import { RunScores } from "@/features/quality/run-scores";
import { EarlierTurns } from "@/features/runs/earlier-turns";
import { RunList, StatusBadge } from "@/features/runs/run-list";
import { Timeline } from "@/features/runs/timeline";
import { Button } from "@/components/ui/button";
import { Card, Loading, Note, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { RunDetails } from "@/lib/types";
import { ago, money, versionWords } from "@/lib/words";
import { useChange } from "@/lib/use-api";
import { isOver, useLiveRun } from "@/lib/use-live-run";

export default function RunPage() {
  const { runId } = useParams<{ runId: string }>();
  const { data, error } = useLiveRun(runId);
  return (
    <div className="mx-auto max-w-5xl p-6 lg:p-8">
      {data ? <Run details={data} /> : <Loading error={error} />}
    </div>
  );
}

function Run({ details }: { details: RunDetails }) {
  const { run, input, answer, steps, teamRuns } = details;
  return (
    <>
      <PageHead
        title={run.title}
        text={`${run.agentName}, ${versionWords(run.version)}. Started ${ago(run.createdAt)}.`}
      >
        <StatusBadge status={run.status} />
        <Actions details={details} />
      </PageHead>
      {run.parentRunId && (
        <p className="-mt-4 mb-4 text-sm">
          <Link href={`/runs/${run.parentRunId}`} className="text-accent underline">
            Open the run that this one works for
          </Link>
        </p>
      )}
      {run.reason && <Note tone={run.status === "FAILED" ? "bad" : "plain"}>{run.reason}</Note>}
      {run.status === "WAITING" && (
        <Note tone="warn">
          A person must decide before this can go on.{" "}
          <Link href="/approvals" className="font-medium underline">
            Open approvals
          </Link>
        </Note>
      )}
      <div className="mt-6 grid gap-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)]">
        <div className="space-y-6">
          {run.conversationId && <EarlierTurns runId={run.runId} />}
          <section>
            <h2 className="mb-2 font-semibold">Task</h2>
            <p className="break-words whitespace-pre-wrap text-muted">{input}</p>
          </section>
          <section>
            <h2 className="mb-2 font-semibold">Answer</h2>
            <p className="break-words whitespace-pre-wrap">
              {answer ?? <span className="text-muted">{isOver(details) ? "None" : "Not yet"}</span>}
            </p>
          </section>
          {isOver(details) && <Opinions runId={run.runId} />}
          {isOver(details) && <RunScores runId={run.runId} />}
          <p className="text-xs text-muted">
            {run.tokens.toLocaleString("en-IN")} tokens, {money(run.cost, run.currency)}
          </p>
        </div>
        <section>
          <h2 className="mb-3 font-semibold">Steps</h2>
          <Card className="py-4 pr-3 pl-7">
            {steps.length ? (
              <Timeline runId={run.runId} steps={steps} currency={run.currency} />
            ) : (
              <p className="text-muted">Nothing yet</p>
            )}
          </Card>
        </section>
      </div>
      {teamRuns.length > 0 && <Conversation runId={run.runId} isOver={isOver(details)} />}
      {teamRuns.length > 0 && (
        <section className="mt-8">
          <h2 className="mb-3 font-semibold">Work of the team</h2>
          <RunList runs={teamRuns} />
        </section>
      )}
    </>
  );
}

function Actions({ details }: { details: RunDetails }) {
  const { runId, agentId } = details.run;
  const router = useRouter();
  const stop = useChange(() => api.post("runtime", `runs/${runId}/stop`), {
    done: "The run stops now",
    refresh: ["runtime"],
  });
  const toTest = useChange(() => api.post("studio", `agents/${agentId}/test-cases/from-run`, { runId }), {
    done: "Saved. Say what the right answer is, then confirm it",
    refresh: ["studio"],
    then: () => router.push(`/agents/${agentId}/quality/cases`),
  });
  return isOver(details) ? (
    <Button isBusy={toTest.isPending} onClick={() => toTest.mutate(undefined)}>
      <FlaskConical className="size-4" aria-hidden /> Make a test case
    </Button>
  ) : (
    <Button look="danger" isBusy={stop.isPending} onClick={() => stop.mutate(undefined)}>
      <Square className="size-3.5" aria-hidden /> Stop
    </Button>
  );
}
