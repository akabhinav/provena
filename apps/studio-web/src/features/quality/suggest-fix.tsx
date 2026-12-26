"use client";

import { SuggestButton } from "@/features/builder/suggest-button";
import { api } from "@/lib/api";
import type { AgentView } from "@/lib/types";
import { useChange } from "@/lib/use-api";

const FIND_A_FIX = "Find out why this went wrong, and change the agent so that it goes well next time.";

/** From what went wrong to a better draft. The next test shows if it helped. */
export function SuggestFix({ view, wentWrong }: { view: AgentView; wentWrong: string[] }) {
  const save = useChange(
    (spec: unknown) => api.put("studio", `agents/${view.agentId}/draft`, { revision: view.revision, spec }),
    { done: "The draft is changed. Test it again to see if it helped", refresh: ["studio"] },
  );
  if (wentWrong.length === 0) return null;
  return (
    <SuggestButton
      label="Suggest a fix"
      message={FIND_A_FIX}
      wentWrong={wentWrong}
      spec={view.draft}
      onAccept={(answer) => save.mutate(answer.proposal)}
    />
  );
}
