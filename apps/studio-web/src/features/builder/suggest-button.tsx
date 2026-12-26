"use client";

import { useState } from "react";
import { Sparkles } from "lucide-react";
import { Proposal, withBefore } from "./proposal";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Loading, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { AgentSpec, CopilotAnswer } from "@/lib/types";
import { useChange } from "@/lib/use-api";

interface Props {
  label: string;
  /** What the copilot should do, and the reports that it should look at. */
  message: string;
  wentWrong?: string[];
  spec: AgentSpec;
  onAccept: (answer: CopilotAnswer) => void;
}

const MOST_REPORTS = 20;
const LONGEST_REPORT = 2000;

/** One click asks the copilot for one thing. Nothing changes before the person accepts. */
export function SuggestButton({ label, message, wentWrong = [], spec, onAccept }: Props) {
  const [isOpen, setOpen] = useState(false);
  const ask = useChange(() =>
    api.post<CopilotAnswer>("studio", "copilot", {
      message,
      spec,
      wentWrong: wentWrong.slice(0, MOST_REPORTS).map((report) => report.slice(0, LONGEST_REPORT)),
    }),
  );
  const answer = ask.data;
  const open = () => {
    setOpen(true);
    ask.mutate(undefined);
  };
  return (
    <>
      <Button small onClick={open}>
        <Sparkles className="size-3.5" aria-hidden /> {label}
      </Button>
      <Dialog
        title={label}
        text="A suggestion. Nothing changes before you accept."
        isOpen={isOpen}
        onClose={() => setOpen(false)}
      >
        {!answer && <Loading error={ask.error} />}
        {answer && (
          <div className="space-y-3">
            <p className="whitespace-pre-wrap">{answer.reply}</p>
            {answer.changes.length > 0 && (
              <Proposal
                changes={withBefore(spec, answer.changes)}
                onDecide={(decision) => {
                  setOpen(false);
                  if (decision === "accepted") onAccept(answer);
                }}
              />
            )}
            {answer.problems.map((problem) => (
              <Note key={problem.message} tone="warn">
                {problem.message}
              </Note>
            ))}
          </div>
        )}
      </Dialog>
    </>
  );
}
