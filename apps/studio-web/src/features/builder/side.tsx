"use client";

import { useState } from "react";
import { Copilot } from "./copilot";
import type { Draft } from "./use-draft";
import { Chat } from "@/features/chat/chat";
import { DraftNote } from "@/features/chat/draft-note";
import { cn } from "@/lib/cn";

const TABS = { copilot: "Copilot", try: "Try it" } as const;
type Tab = keyof typeof TABS;

/** Change the agent and try it in the same place. Both talks stay while a person moves between them. */
export function Side({ agentId, draft }: { agentId: string; draft: Draft }) {
  const [open, setOpen] = useState<Tab>("copilot");
  return (
    <div className="flex h-full flex-col">
      <div role="tablist" aria-label="Copilot or try it" className="flex gap-4 border-b border-line px-4">
        {(Object.keys(TABS) as Tab[]).map((tab) => (
          <button
            key={tab}
            role="tab"
            aria-selected={open === tab}
            onClick={() => setOpen(tab)}
            className={cn(
              "cursor-pointer border-b-2 border-transparent py-2 text-muted hover:text-ink",
              open === tab && "border-accent font-medium text-ink",
            )}
          >
            {TABS[tab]}
          </button>
        ))}
      </div>
      <div role="tabpanel" className={cn("min-h-0 flex-1", open !== "copilot" && "hidden")}>
        <Copilot draft={draft} />
      </div>
      <div role="tabpanel" className={cn("min-h-0 flex-1", open !== "try" && "hidden")}>
        <Chat
          agentId={agentId}
          isDraft
          isNarrow
          isReady={draft.saving === "saved" && draft.problems.length === 0}
        >
          <DraftNote problem={draft.problems[0]?.message} />
        </Chat>
      </div>
    </div>
  );
}
