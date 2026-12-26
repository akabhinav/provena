"use client";

import { useEffect, useRef, useState } from "react";
import { RotateCcw, Send } from "lucide-react";
import { useSiteChat } from "./use-site-chat";
import type { Line } from "./visitor";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";

const WAITING_WORDS = {
  WORKING: "Writing…",
  ASKING_A_PERSON: "A person looks at this first. You can leave this open, or come back later.",
  NO_ANSWER: "Sorry, I could not answer this. Please try it in other words.",
};

/** The chat that visitors of a website see. */
export function SiteChat({ channelId }: { channelId: string }) {
  const chat = useSiteChat(channelId);
  const end = useRef<HTMLDivElement>(null);
  useEffect(() => void end.current?.scrollIntoView({ block: "end" }), [chat.lines]);
  if (chat.isMissing) return <p className="p-6 text-muted">This chat is closed.</p>;
  return (
    <div className="flex h-dvh flex-col bg-surface">
      <title>{chat.title ?? "Chat"}</title>
      <header className="flex items-center gap-2 border-b border-line px-4 py-3 pr-14">
        <h1 className="min-w-0 flex-1 truncate font-semibold">{chat.title ?? " "}</h1>
        {chat.lines.length > 0 && (
          <Button small look="quiet" aria-label="Start again" onClick={chat.startAgain}>
            <RotateCcw className="size-4" />
          </Button>
        )}
      </header>
      <div className="flex-1 space-y-4 overflow-y-auto p-4" aria-live="polite">
        <p className="w-fit max-w-[85%] rounded-lg bg-sunken px-3 py-2">
          Hello! An AI answers here, and it can make mistakes. How can I help?
        </p>
        {chat.lines.map((line) => (
          <Said key={line.id} line={line} />
        ))}
        {chat.problem && (
          <p role="alert" className="text-bad">
            {chat.problem}
          </p>
        )}
        <div ref={end} />
      </div>
      <Write isBusy={chat.isBusy} onSend={chat.send} />
    </div>
  );
}

function Said({ line }: { line: Line }) {
  const state = line.answer?.state ?? "WORKING";
  return (
    <div className="space-y-2">
      <p className="ml-auto w-fit max-w-[85%] rounded-lg bg-accent-soft px-3 py-2 break-words whitespace-pre-wrap">
        {line.question}
      </p>
      <p className="w-fit max-w-[85%] rounded-lg bg-sunken px-3 py-2 break-words whitespace-pre-wrap">
        {state === "ANSWERED" ? (
          line.answer?.text
        ) : (
          <span className="text-muted">{WAITING_WORDS[state]}</span>
        )}
      </p>
    </div>
  );
}

function Write({ isBusy, onSend }: { isBusy: boolean; onSend: (text: string) => Promise<boolean> }) {
  const [text, setText] = useState("");
  const submit = async () => {
    if (text.trim() && !isBusy && (await onSend(text.trim()))) setText("");
  };
  return (
    <form
      className="flex items-end gap-2 border-t border-line p-3"
      onSubmit={(event) => {
        event.preventDefault();
        void submit();
      }}
    >
      <Textarea
        aria-label="Your message"
        className="max-h-32 min-h-11"
        rows={1}
        maxLength={4000}
        value={text}
        placeholder="Write a message"
        onChange={(event) => setText(event.target.value)}
        onKeyDown={(event) => {
          if (event.key !== "Enter" || event.shiftKey) return;
          event.preventDefault();
          void submit();
        }}
      />
      <Button look="main" type="submit" aria-label="Send" disabled={isBusy || !text.trim()}>
        <Send className="size-4" aria-hidden />
      </Button>
    </form>
  );
}
