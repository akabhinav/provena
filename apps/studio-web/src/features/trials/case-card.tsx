import type { ReactNode } from "react";
import Link from "next/link";
import { type TrialCase, type Verdict, VERDICT_WORDS } from "./types";
import { Button } from "@/components/ui/button";
import { Badge, Card, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { STATUS_WORDS } from "@/lib/words";
import { useChange } from "@/lib/use-api";

const CHOICES: { verdict: Verdict; text: string }[] = [
  { verdict: "SAME", text: "Same" },
  { verdict: "AGENT_BETTER", text: "Agent was right" },
  { verdict: "PEOPLE_BETTER", text: "People were right" },
];

/** One old case: people on the left, the agent on the right, and who was right below. */
export function CaseCard({ one }: { one: TrialCase }) {
  const decide = useChange(
    (verdict: Verdict) => api.put("runtime", `trial-cases/${one.run.runId}/verdict`, { verdict }),
    { done: "Saved", refresh: ["runtime"] },
  );
  const status = STATUS_WORDS[one.run.status];
  const isFinished = one.run.status === "FINISHED";
  return (
    <Card className="p-4">
      <div className="mb-3 flex flex-wrap items-start gap-2">
        <h3 className="min-w-0 flex-1 font-medium break-words">{one.input}</h3>
        {one.verdict ? (
          <Badge tone={VERDICT_WORDS[one.verdict].tone}>{VERDICT_WORDS[one.verdict].text}</Badge>
        ) : (
          <Badge tone={status.tone}>{isFinished ? "Comparing" : status.text}</Badge>
        )}
      </div>
      <div className="grid gap-4 md:grid-cols-2">
        <Side title="People did">{one.peopleDid}</Side>
        <Side title="The agent would have done">
          {one.actions.map((action, index) => (
            <Action key={index} action={action} />
          ))}
          {isFinished && one.actions.length === 0 && (
            <span className="mb-1 block text-muted">No change in any app</span>
          )}
          {one.agentSaid ?? one.run.reason}
        </Side>
      </div>
      {one.reason && !one.decidedBy && (
        <div className="mt-3">
          <Note>AI judge: {one.reason}</Note>
        </div>
      )}
      <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-muted">
        <Link className="underline" href={`/runs/${one.run.runId}`}>
          Every step
        </Link>
        {one.decidedBy && <span>Decided by {one.decidedBy}</span>}
        {isFinished && (
          <span className="ml-auto flex flex-wrap gap-1.5">
            {CHOICES.map((choice) => (
              <Button
                key={choice.verdict}
                small
                aria-pressed={one.verdict === choice.verdict}
                disabled={one.verdict === choice.verdict}
                onClick={() => decide.mutate(choice.verdict)}
              >
                {choice.text}
              </Button>
            ))}
          </span>
        )}
      </div>
    </Card>
  );
}

function Side({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <p className="mb-1 text-xs font-medium text-muted">{title}</p>
      <div className="break-words whitespace-pre-wrap">{children}</div>
    </div>
  );
}

function Action({ action }: { action: TrialCase["actions"][number] }) {
  const values = Object.entries(action.arguments)
    .map(([name, value]) => `${name.replaceAll("_", " ")}: ${String(value)}`)
    .join(", ");
  return (
    <span className="mb-2 block rounded-md bg-sunken px-2.5 py-1.5">
      <span className="flex flex-wrap items-center gap-2">
        <span className="font-mono text-xs font-medium">{action.tool}</span>
        <Badge tone={action.wouldAsk ? "warn" : "good"}>
          {action.wouldAsk ? "After asking a person" : "Alone"}
        </Badge>
      </span>
      <span className="mt-0.5 block text-xs text-muted">{values}</span>
    </span>
  );
}
