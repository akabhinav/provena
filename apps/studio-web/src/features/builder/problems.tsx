"use client";

import { CircleAlert, CircleCheck, Wand } from "lucide-react";
import { partOf } from "./graph";
import type { Draft } from "./use-draft";
import { Button } from "@/components/ui/button";

/** Each problem says what is wrong in plain words. Where the fix is clear, one click makes it. */
export function Problems({ draft, onSelect }: { draft: Draft; onSelect: (part: string) => void }) {
  if (draft.problems.length === 0) {
    return (
      <p className="flex items-center gap-2 px-4 py-2.5 text-good">
        <CircleCheck className="size-4" aria-hidden /> The design is complete. You can test it now.
      </p>
    );
  }
  return (
    <ul className="max-h-40 divide-y divide-line overflow-y-auto" aria-label="Problems in the design">
      {draft.problems.map((problem, index) => (
        <li key={index} className="flex items-center gap-3 px-4 py-2">
          <CircleAlert className="size-4 shrink-0 text-bad" aria-hidden />
          <button
            className="min-w-0 flex-1 cursor-pointer text-left hover:underline"
            onClick={() => onSelect(partOf(problem.path))}
          >
            {problem.message}
          </button>
          {problem.fix.length > 0 && (
            <Button small onClick={() => draft.edit(...problem.fix)}>
              <Wand className="size-3.5" aria-hidden /> Fix it
            </Button>
          )}
        </li>
      ))}
    </ul>
  );
}
