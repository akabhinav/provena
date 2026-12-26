"use client";

import dynamic from "next/dynamic";
import { useEffect, useState } from "react";
import { Redo2, Undo2 } from "lucide-react";
import { Panel } from "./panel";
import { Problems } from "./problems";
import { Side } from "./side";
import { useDraft, type Draft } from "./use-draft";
import { Button } from "@/components/ui/button";
import { Note } from "@/components/ui/parts";
import type { AgentView } from "@/lib/types";

// The canvas measures the screen, so it can only be drawn in the browser.
const Canvas = dynamic(() => import("./canvas").then((part) => part.Canvas), { ssr: false });

const SAVE_WORDS = {
  saved: "Saved",
  waiting: "Changes not saved yet",
  saving: "Saving",
  conflict: "Not saved",
  failed: "Not saved",
};

/** Talk on the left, the picture in the middle, details on the right. All three show one spec. */
export function Builder({ view }: { view: AgentView }) {
  const draft = useDraft(view);
  const [selected, setSelected] = useState("agent");
  useUndoKeys(draft);
  return (
    <div className="grid border-t border-line lg:h-[calc(100dvh-6.0625rem)] lg:grid-cols-[16rem_minmax(0,1fr)_18rem] 2xl:grid-cols-[19rem_minmax(0,1fr)_20rem]">
      <aside
        aria-label="Copilot and try it"
        className="min-h-0 border-line bg-surface max-lg:order-2 max-lg:border-t lg:border-r"
      >
        <Side agentId={view.agentId} draft={draft} />
      </aside>
      <div className="flex min-h-0 flex-col">
        <div className="flex items-center gap-1 px-3 py-2">
          <Button small look="quiet" aria-label="Undo" disabled={!draft.past.length} onClick={draft.undo}>
            <Undo2 className="size-4" />
          </Button>
          <Button small look="quiet" aria-label="Redo" disabled={!draft.future.length} onClick={draft.redo}>
            <Redo2 className="size-4" />
          </Button>
          <span className="ml-auto text-xs text-muted" role="status">
            {SAVE_WORDS[draft.saving]}
          </span>
        </div>
        <SaveTrouble draft={draft} />
        <div className="h-96 min-h-0 lg:h-auto lg:flex-1">
          <Canvas draft={draft} selected={selected} onSelect={setSelected} />
        </div>
        <div className="border-t border-line bg-surface">
          <Problems draft={draft} onSelect={setSelected} />
        </div>
      </div>
      <aside
        aria-label="Settings"
        className="min-h-0 overflow-y-auto border-line bg-surface max-lg:border-t lg:border-l"
      >
        <Panel draft={draft} selected={selected} onSelect={setSelected} />
      </aside>
    </div>
  );
}

function SaveTrouble({ draft }: { draft: Draft }) {
  if (draft.saving !== "conflict" && draft.saving !== "failed") return null;
  const isConflict = draft.saving === "conflict";
  return (
    <div className="px-3 pb-2">
      <Note tone="bad">
        <span className="flex items-center justify-between gap-3">
          {draft.message}
          <Button small onClick={isConflict ? draft.loadTheirs : draft.saveAgain}>
            {isConflict ? "Load the newer version" : "Try again"}
          </Button>
        </span>
      </Note>
    </div>
  );
}

function useUndoKeys(draft: Draft) {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const isTyping =
        event.target instanceof HTMLElement && /^(INPUT|TEXTAREA|SELECT)$/.test(event.target.tagName);
      if (isTyping || !(event.metaKey || event.ctrlKey) || event.key.toLowerCase() !== "z") return;
      event.preventDefault();
      if (event.shiftKey) draft.redo();
      else draft.undo();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [draft]);
}
