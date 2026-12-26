"use client";

import { useState } from "react";
import {
  Bot,
  Box,
  BookOpen,
  Brain,
  ChevronRight,
  Clock,
  GraduationCap,
  MessageCircleQuestionMark,
  MessageSquareText,
  UserRound,
  Users,
  Wrench,
  type LucideIcon,
} from "lucide-react";
import { Code, Loading } from "@/components/ui/parts";
import { cn } from "@/lib/cn";
import type { RunStep } from "@/lib/types";
import { duration, money } from "@/lib/words";
import { useRead } from "@/lib/use-api";

const ICONS: Record<RunStep["kind"], LucideIcon> = {
  MODEL: Bot,
  TOOL: Wrench,
  SEARCH: BookOpen,
  PERSON: UserRound,
  TEAM: Users,
  QUESTION: MessageCircleQuestionMark,
  NOTE: MessageSquareText,
  MEMORY: Brain,
  SKILL: GraduationCap,
  CUSTOM: Box,
  WAIT: Clock,
};

const TALK: Partial<Record<RunStep["kind"], string>> = { QUESTION: "Asked ", NOTE: "Told " };

const TRIAL_WORDS: Record<string, string> = {
  would_do: "would have done this",
  would_ask: "would have asked a person",
};

/** Every step of a run in order. A click shows exactly what went in and what came out. */
export function Timeline({ runId, steps, currency }: { runId: string; steps: RunStep[]; currency: string }) {
  const [open, setOpen] = useState<string>();
  return (
    <ol className="relative">
      {steps.map((step) => {
        const Icon = ICONS[step.kind];
        const isOpen = open === step.key;
        const isGood = step.status === "finished";
        const word = TRIAL_WORDS[step.status] ?? step.status.replaceAll("_", " ");
        return (
          <li key={step.key} className="relative border-l border-line pb-1 pl-5 last:border-transparent">
            <span
              className={cn(
                "absolute top-1.5 -left-3 grid size-6 place-items-center rounded-full border border-line bg-surface text-muted",
                !isGood && "text-warn",
              )}
            >
              <Icon className="size-3.5" aria-hidden />
            </span>
            <button
              aria-expanded={isOpen}
              onClick={() => setOpen(isOpen ? undefined : step.key)}
              className="flex w-full cursor-pointer items-center gap-3 rounded-md px-2 py-1.5 text-left hover:bg-sunken"
            >
              <span className="min-w-0 flex-1 truncate">{(TALK[step.kind] ?? "") + step.title}</span>
              {!isGood && <span className="text-xs text-warn">{word}</span>}
              <span className="text-xs text-muted tabular-nums">
                {step.cost > 0 && `${money(step.cost, currency)}, `}
                {duration(step.millis)}
              </span>
              <ChevronRight
                className={cn("size-4 text-muted transition-transform", isOpen && "rotate-90")}
                aria-hidden
              />
            </button>
            {isOpen && <StepContent runId={runId} step={step} />}
          </li>
        );
      })}
    </ol>
  );
}

function StepContent({ runId, step }: { runId: string; step: RunStep }) {
  const path = `runs/${runId}/steps/${encodeURIComponent(step.key)}`;
  const { data, error } = useRead<{ input: string | null; output: string | null }>("runtime", path);
  if (!data) return <Loading error={error} />;
  return (
    <div className="mb-3 grid gap-3 px-2 py-2 xl:grid-cols-2">
      {[
        { title: step.kind === "MODEL" ? "What the model saw" : "What went in", text: data.input },
        { title: "What came out", text: data.output },
      ].map(({ title, text }) => (
        <div key={title} className="min-w-0">
          <p className="mb-1 text-xs font-medium text-muted">{title}</p>
          <Code>{text ? pretty(text) : "Nothing"}</Code>
        </div>
      ))}
    </div>
  );
}

function pretty(text: string): string {
  try {
    return JSON.stringify(JSON.parse(text), null, 2).replaceAll("\\n", "\n").replaceAll('\\"', '"');
  } catch {
    return text;
  }
}
