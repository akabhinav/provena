"use client";

import { PromptButton } from "./prompt-button";
import { SuggestButton } from "./suggest-button";
import type { Draft } from "./use-draft";

const WRITE_BETTER =
  "Rewrite the role so that a model can follow it well. Keep the meaning, and do not invent rules or numbers. " +
  "Say the result first, then the steps, when the work is done, what it must never do, and what it does " +
  "when something is missing.";

/** Help with the words that decide how well an agent works. */
export function WriteBetter({ draft }: { draft: Draft }) {
  return (
    <div className="flex flex-wrap gap-2">
      <SuggestButton
        label="Write it better"
        message={WRITE_BETTER}
        spec={draft.spec}
        onAccept={(answer) => draft.edit(...answer.changes)}
      />
      <PromptButton spec={draft.spec} />
    </div>
  );
}
