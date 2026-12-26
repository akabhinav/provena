"use client";

import { useState, type ReactNode } from "react";
import { RotateCcw, Send } from "lucide-react";
import { Exchange } from "./exchange";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";
import { cn } from "@/lib/cn";

interface Props {
  agentId: string;
  /** A draft is only tried out: a model plays the apps, and nothing real happens. */
  isDraft: boolean;
  isReady: boolean;
  isNarrow?: boolean;
  /** Stands here until the first message. */
  children: ReactNode;
}

/** A talk with an agent. Every message is a normal run, so it has all checks and limits. */
export function Chat({ agentId, isDraft, isReady, isNarrow, children }: Props) {
  const [conversationId, setConversationId] = useState(() => crypto.randomUUID());
  const [sent, setSent] = useState<{ runId: string; text: string }[]>([]);
  const [text, setText] = useState("");
  const send = useChange(
    async (input: string) => {
      const message = { input, conversationId };
      const { runId } = isDraft
        ? await api.post<{ runId: string }>("studio", `agents/${agentId}/draft/runs`, message)
        : await api.post<{ runId: string }>("runtime", "runs", { agentId, ...message });
      return { runId, text: input };
    },
    {
      then: (message) => {
        setSent((before) => [...before, message]);
        setText("");
      },
    },
  );
  const submit = () => {
    if (text.trim() && !send.isPending && isReady) send.mutate(text.trim());
  };
  const startAgain = () => {
    setSent([]);
    setConversationId(crypto.randomUUID());
  };
  return (
    <div className={cn("flex flex-col", isNarrow ? "h-full min-h-72" : "gap-6")}>
      <div className={cn("space-y-6", isNarrow && "flex-1 overflow-y-auto p-4")}>
        {sent.length === 0 && children}
        {sent.map((message) => (
          <Exchange key={message.runId} {...message} />
        ))}
      </div>
      <form
        className={cn(
          "bg-surface",
          isNarrow
            ? "border-t border-line p-3"
            : "sticky bottom-4 rounded-lg border border-line p-2 shadow-md",
        )}
        onSubmit={(event) => {
          event.preventDefault();
          submit();
        }}
      >
        <Textarea
          aria-label="Task"
          className={cn("min-h-16", !isNarrow && "border-0")}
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
        <div className="mt-2 flex justify-end gap-2">
          {sent.length > 0 && (
            <Button look="quiet" onClick={startAgain}>
              <RotateCcw className="size-4" aria-hidden /> New talk
            </Button>
          )}
          <Button look="main" type="submit" isBusy={send.isPending} disabled={!text.trim() || !isReady}>
            <Send className="size-4" aria-hidden /> Send
          </Button>
        </div>
      </form>
    </div>
  );
}
