"use client";

import { useState } from "react";
import { Check, Send, Sparkles, X } from "lucide-react";
import type { Draft } from "./use-draft";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";
import { api } from "@/lib/api";
import type { CopilotAnswer, SpecChange } from "@/lib/types";
import { useChange } from "@/lib/use-api";

/** The old value is kept here, because it is gone from the draft once the person accepts. */
type ShownChange = SpecChange & { before: unknown };

interface Message {
  isPerson: boolean;
  text: string;
  changes?: ShownChange[];
  answer?: "accepted" | "refused";
}

/** People say what they want. The copilot proposes edits, and nothing changes before they accept. */
export function Copilot({ draft }: { draft: Draft }) {
  const [messages, setMessages] = useState<Message[]>([]);
  const [text, setText] = useState("");
  const ask = useChange(
    (message: string) =>
      api.post<CopilotAnswer>("studio", "copilot", {
        message,
        spec: draft.spec,
        earlier: messages.slice(-10).map(({ isPerson, text }) => ({ isPerson, text })),
      }),
    {
      then: (answer) =>
        add({ isPerson: false, text: answer.reply, changes: withBefore(draft.spec, answer.changes) }),
    },
  );
  const add = (message: Message) => setMessages((before) => [...before, message]);
  const send = () => {
    const message = text.trim();
    if (!message || ask.isPending) return;
    add({ isPerson: true, text: message });
    setText("");
    ask.mutate(message);
  };
  const decide = (index: number, answer: "accepted" | "refused") => {
    const changes = messages[index]?.changes ?? [];
    if (answer === "accepted") draft.edit(...changes.map(({ kind, path, value }) => ({ kind, path, value })));
    setMessages((before) => before.map((message, at) => (at === index ? { ...message, answer } : message)));
  };
  return (
    <div className="flex h-full min-h-72 flex-col">
      <div className="flex-1 space-y-3 overflow-y-auto p-4" aria-live="polite">
        {messages.length === 0 && (
          <div className="text-muted">
            <Sparkles className="mb-2 size-5 text-accent" aria-hidden />
            Say what the agent should do, or what should change. You see each edit before it counts.
          </div>
        )}
        {messages.map((message, index) => (
          <div key={index} className={message.isPerson ? "ml-6 rounded-lg bg-accent-soft px-3 py-2" : "mr-2"}>
            <p className="whitespace-pre-wrap">{message.text}</p>
            {!!message.changes?.length && (
              <Proposal message={message} onDecide={(answer) => decide(index, answer)} />
            )}
          </div>
        ))}
        {ask.isPending && <p className="animate-pulse text-muted">Thinking</p>}
      </div>
      <form
        className="border-t border-line p-3"
        onSubmit={(event) => {
          event.preventDefault();
          send();
        }}
      >
        <Textarea
          aria-label="Message to the copilot"
          placeholder="Ask a person for payments above 10,000"
          value={text}
          onChange={(event) => setText(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Enter" && !event.shiftKey) {
              event.preventDefault();
              send();
            }
          }}
        />
        <Button
          look="main"
          type="submit"
          isBusy={ask.isPending}
          disabled={!text.trim()}
          className="mt-2 w-full"
        >
          <Send className="size-4" aria-hidden /> Send
        </Button>
      </form>
    </div>
  );
}

function Proposal({
  message,
  onDecide,
}: {
  message: Message;
  onDecide: (answer: "accepted" | "refused") => void;
}) {
  return (
    <div className="mt-2 rounded-md border border-line">
      <ul className="divide-y divide-line font-mono text-xs">
        {message.changes?.map((change, index) => (
          <li key={index} className="space-y-1 p-2">
            <span className="block text-muted">{change.path}</span>
            {change.kind !== "add" && (
              <span className="block break-words text-bad line-through">{show(change.before)}</span>
            )}
            {change.kind !== "remove" && (
              <span className="block break-words text-good">{show(change.value)}</span>
            )}
          </li>
        ))}
      </ul>
      <div className="flex gap-2 border-t border-line p-2">
        {message.answer ? (
          <span className="text-xs text-muted">
            {message.answer === "accepted" ? "You accepted this" : "You refused this"}
          </span>
        ) : (
          <>
            <Button small look="main" onClick={() => onDecide("accepted")}>
              <Check className="size-3.5" aria-hidden /> Accept
            </Button>
            <Button small onClick={() => onDecide("refused")}>
              <X className="size-3.5" aria-hidden /> Refuse
            </Button>
          </>
        )}
      </div>
    </div>
  );
}

function withBefore(spec: unknown, changes: SpecChange[]): ShownChange[] {
  return changes.map((change) => ({ ...change, before: valueAt(spec, change.path) }));
}

function valueAt(spec: unknown, path: string): unknown {
  return path
    .slice(1)
    .split("/")
    .reduce((box, key) => (box as Record<string, unknown> | undefined)?.[key], spec);
}

function show(value: unknown): string {
  if (value === undefined) return "nothing";
  return typeof value === "string" ? value : JSON.stringify(value);
}
