"use client";

import { useState } from "react";
import Link from "next/link";
import { CornerDownRight, MoveRight } from "lucide-react";
import { Card } from "@/components/ui/parts";
import { cn } from "@/lib/cn";
import type { TeamMessage } from "@/lib/types";
import { useRead } from "@/lib/use-api";

const VERBS: Record<TeamMessage["kind"], string> = { TASK: "gives work to", QUESTION: "asks", NOTE: "tells" };
const SLOW_LOOK = 3_000;

/** Everything that the agents of a case said to each other. A question stands under the work that led to it. */
export function Conversation({ runId, isOver }: { runId: string; isOver: boolean }) {
  const [only, setOnly] = useState<string>();
  const path = `runs/${runId}/messages`;
  const { data = [] } = useRead<TeamMessage[]>("runtime", path, { every: isOver ? undefined : SLOW_LOOK });
  if (data.length === 0) return null;
  const agents = [...new Set(data.flatMap(({ from, to }) => [from, to]))];
  const shown = only ? data.filter(({ from, to }) => from === only || to === only) : data;
  const count = (kind: TeamMessage["kind"]) => data.filter((message) => message.kind === kind).length;
  return (
    <section className="mt-8" aria-label="What the agents said to each other">
      <h2 className="font-semibold">What the agents said to each other</h2>
      <p className="mb-3 text-muted">
        {agents.length} agents, {count("TASK")} pieces of work, {count("QUESTION")} questions and{" "}
        {count("NOTE")} notes
      </p>
      <div role="group" aria-label="Show one agent" className="mb-3 flex flex-wrap gap-1.5">
        {[undefined, ...agents].map((name) => (
          <button
            key={name ?? "all"}
            type="button"
            aria-pressed={only === name}
            onClick={() => setOnly(name)}
            className={cn(
              "cursor-pointer rounded-full border border-line px-3 py-1 text-xs font-medium text-muted hover:text-ink",
              only === name && "border-accent bg-accent-soft text-ink",
            )}
          >
            {name ? nameOf(name) : "Everybody"}
          </button>
        ))}
      </div>
      <Card className="px-4 py-2">
        <Messages messages={shown} all={shown} depth={0} />
      </Card>
    </section>
  );
}

/** At the top stand the messages whose own reason is not shown. */
function Messages({ messages, all, depth }: { messages: TeamMessage[]; all: TeamMessage[]; depth: number }) {
  const list =
    depth === 0
      ? messages.filter(({ fromRunId }) => !all.some(({ toRunId }) => toRunId === fromRunId))
      : messages;
  return (
    <ol className={cn(depth === 0 ? "divide-y divide-line" : "mt-2 space-y-2 border-l-2 border-line pl-4")}>
      {list.map((message) => {
        const inside = all.filter(({ fromRunId }) => fromRunId === message.toRunId);
        return (
          <li key={message.messageId} className={depth === 0 ? "py-3" : undefined}>
            <Said message={message} />
            {inside.length > 0 && <Messages messages={inside} all={all} depth={depth + 1} />}
            <Answer message={message} />
          </li>
        );
      })}
    </ol>
  );
}

function Said({ message }: { message: TeamMessage }) {
  const { from, to, kind, text, status } = message;
  return (
    <>
      <p className="flex flex-wrap items-center gap-x-1.5 text-xs text-muted">
        <span className="font-semibold text-ink">{nameOf(from)}</span> {VERBS[kind]}
        <MoveRight className="size-3" aria-hidden />
        <span className="font-semibold text-ink">{nameOf(to)}</span>
        {kind === "NOTE" && status === "OPEN" && <span className="text-warn">not read yet</span>}
      </p>
      <p className="mt-0.5 break-words whitespace-pre-wrap">{text}</p>
    </>
  );
}

function Answer({ message: { to, toRunId, answer, status } }: { message: TeamMessage }) {
  if (!toRunId) return null;
  return (
    <div className="mt-2 flex gap-2 rounded-md bg-sunken px-3 py-2">
      <CornerDownRight className="mt-0.5 size-3.5 shrink-0 text-muted" aria-hidden />
      <div className="min-w-0 flex-1">
        <p className="text-xs">
          <Link href={`/runs/${toRunId}`} className="font-semibold hover:underline">
            {nameOf(to)}
          </Link>{" "}
          <span className={status === "FAILED" ? "text-bad" : "text-muted"}>
            {status === "OPEN" ? "is working on it" : status === "FAILED" ? "could not do it" : "answers"}
          </span>
        </p>
        {answer && <p className="mt-0.5 break-words whitespace-pre-wrap">{answer}</p>}
      </div>
    </div>
  );
}

/** "price-negotiator" becomes "Price negotiator". */
function nameOf(shortName: string): string {
  const words = shortName.replaceAll("-", " ");
  return words.charAt(0).toUpperCase() + words.slice(1);
}
