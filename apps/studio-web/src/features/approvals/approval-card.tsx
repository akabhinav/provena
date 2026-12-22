"use client";

import Link from "next/link";
import { useState } from "react";
import { Check, Pencil, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Field, Input, Textarea } from "@/components/ui/form";
import { Card, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Approval } from "@/lib/types";
import { ago } from "@/lib/words";
import { useChange } from "@/lib/use-api";

/** One exact action. The decision counts for these values and for nothing else. */
export function ApprovalCard({ approval, mayDecide }: { approval: Approval; mayDecide: boolean }) {
  const [edited, setEdited] = useState<Record<string, unknown>>();
  const [comment, setComment] = useState("");
  const decide = useChange(
    (verdict: string) =>
      api.post("runtime", `approvals/${approval.approvalId}/decision`, {
        verdict,
        comment: comment.trim() || null,
        editedArguments: verdict === "edited" ? edited : null,
      }),
    { done: "Your decision is saved", refresh: ["runtime"] },
  );
  const isCheck = approval.kind === "CHECK";
  const title = `${approval.agentName} ${isCheck ? "does not know if this happened" : "wants to do this"}`;
  return (
    <article aria-label={title}>
      <Card className="p-5">
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <h2 className="text-base font-semibold">{title}</h2>
          <Link href={`/runs/${approval.runId}`} className="text-xs text-muted hover:underline">
            Asked {ago(approval.createdAt)}. See the run
          </Link>
        </div>
        <p className="mt-2 font-mono text-xs text-muted">{approval.tool}</p>
        <Values approval={approval} edited={edited} onEdit={setEdited} />
        <div className="mt-4">
          <Note tone="warn">{approval.reason}</Note>
        </div>
        {mayDecide ? (
          <div className="mt-4 space-y-3">
            <Field label="Comment for the agent (optional)">
              <Textarea
                className="min-h-14"
                value={comment}
                onChange={(event) => setComment(event.target.value)}
              />
            </Field>
            <div className="flex flex-wrap gap-2">
              {isCheck ? (
                <>
                  <Button look="main" isBusy={decide.isPending} onClick={() => decide.mutate("happened")}>
                    It happened
                  </Button>
                  <Button isBusy={decide.isPending} onClick={() => decide.mutate("never_happened")}>
                    It never happened
                  </Button>
                </>
              ) : (
                <>
                  <Button
                    look="main"
                    isBusy={decide.isPending}
                    onClick={() => decide.mutate(edited ? "edited" : "approved")}
                  >
                    <Check className="size-4" aria-hidden />{" "}
                    {edited ? "Ask again with these values" : "Approve"}
                  </Button>
                  <Button look="danger" isBusy={decide.isPending} onClick={() => decide.mutate("rejected")}>
                    <X className="size-4" aria-hidden /> Reject
                  </Button>
                  <Button
                    look="quiet"
                    onClick={() => setEdited(edited ? undefined : { ...approval.arguments })}
                  >
                    <Pencil className="size-4" aria-hidden />{" "}
                    {edited ? "Keep the old values" : "Change values"}
                  </Button>
                </>
              )}
            </div>
          </div>
        ) : (
          <p className="mt-4 text-muted">Somebody with the role {approval.approverRole} decides this.</p>
        )}
      </Card>
    </article>
  );
}

interface ValuesProps {
  approval: Approval;
  edited?: Record<string, unknown>;
  onEdit: (values: Record<string, unknown>) => void;
}

/** What the agent chose, next to what the app itself says. */
function Values({ approval, edited, onEdit }: ValuesProps) {
  const records = Object.entries(approval.records);
  return (
    <div className="mt-3 grid gap-x-8 gap-y-4 sm:grid-cols-2">
      <dl className="space-y-1.5">
        {Object.entries(approval.arguments).map(([name, value]) => (
          <div key={name} className="flex items-center gap-3">
            <dt className="w-28 shrink-0 text-muted">{name.replaceAll("_", " ")}</dt>
            <dd className="min-w-0 flex-1 font-medium break-words tabular-nums">
              {edited ? (
                <Input
                  aria-label={name}
                  value={show(edited[name])}
                  onChange={(event) => onEdit({ ...edited, [name]: readLike(value, event.target.value) })}
                />
              ) : (
                show(value)
              )}
            </dd>
          </div>
        ))}
      </dl>
      {records.length > 0 && (
        <div>
          <p className="mb-1.5 text-xs font-medium text-muted">What the app says</p>
          <dl className="space-y-1.5">
            {records.map(([name, value]) => (
              <div key={name} className="flex gap-3">
                <dt className="min-w-0 flex-1 truncate font-mono text-xs leading-5 text-muted">{name}</dt>
                <dd className="font-medium tabular-nums">{show(value)}</dd>
              </div>
            ))}
          </dl>
        </div>
      )}
    </div>
  );
}

function show(value: unknown): string {
  return typeof value === "object" ? JSON.stringify(value) : String(value ?? "");
}

/** A number stays a number, so the gateway can compare it with the records. */
function readLike(before: unknown, text: string): unknown {
  const number = Number(text);
  return typeof before === "number" && text.trim() !== "" && !Number.isNaN(number) ? number : text;
}
