"use client";

import type { PanelProps } from "./panel";
import { AddStep, PanelTitle } from "./panel-agent";
import { Remove } from "./panel-helpers";
import { CallFields, Together } from "./step-calls";
import { VoteFields } from "./step-vote";
import { ConditionFields } from "./step-condition";
import { EachFields, NextStep, RepeatFields } from "./step-rounds";
import { ModelFields, ValuesFromBefore, WaitFields, type SetPart } from "./step-parts";
import { CAN_FAIL, removeStep, renameStep } from "./steps";
import type { Draft } from "./use-draft";
import { Field, Input, Textarea } from "@/components/ui/form";
import type { Step } from "@/lib/types";
import { STEP_WORDS } from "@/lib/words";

const NEXT_WORDS: Partial<Record<Step["kind"], string>> = { decision: "If yes", repeat: "When it is good" };

export function StepPanel({ draft, index, onSelect }: PanelProps) {
  const steps = draft.spec.steps ?? [];
  const step = steps[index];
  if (!step) return null;
  const path = `/steps/${index}`;
  const set: SetPart = (name, value) => draft.set(`${path}/${name}`, value);
  return (
    <>
      <PanelTitle title={STEP_WORDS[step.kind]} />
      <Field label="Title">
        <Input value={step.title ?? ""} onChange={(event) => set("title", event.target.value)} />
      </Field>
      <Field label="Short name" hint="Later steps use this name to read the result.">
        <Input
          className="font-mono"
          value={step.id}
          onChange={(event) => draft.edit(...renameStep(steps, index, event.target.value))}
        />
      </Field>
      <StepWork draft={draft} step={step} path={path} set={set} />
      {step.kind !== "end" && (
        <NextStep
          label={NEXT_WORDS[step.kind] ?? "Then"}
          steps={steps}
          self={step}
          value={step.next}
          onChange={(id) => set("next", id)}
        />
      )}
      {(step.kind === "decision" || step.kind === "repeat") && (
        <NextStep
          label={step.kind === "repeat" ? "If no round was good enough" : "If no"}
          steps={steps}
          self={step}
          value={step.otherwise}
          onChange={(id) => set("otherwise", id)}
        />
      )}
      {CAN_FAIL.includes(step.kind) && (
        <NextStep
          label="If it fails, or a person says no"
          none="Stop the run"
          steps={steps}
          self={step}
          value={step.on_failure}
          onChange={(id) => set("on_failure", id)}
        />
      )}
      <ValuesFromBefore steps={steps} index={index} />
      <AddStep draft={draft} after={index} onSelect={onSelect} />
      <Remove
        what="this step"
        onClick={() => {
          draft.edit(...removeStep(steps, index));
          onSelect("agent");
        }}
      />
    </>
  );
}

function StepWork({ draft, step, path, set }: { draft: Draft; step: Step; path: string; set: SetPart }) {
  switch (step.kind) {
    case "tool":
    case "agent":
      return <CallFields draft={draft} path={path} call={step} kinds={[step.kind]} />;
    case "each":
      return <EachFields draft={draft} path={path} step={step} set={set} />;
    case "vote":
      return <VoteFields draft={draft} path={path} step={step} set={set} />;
    case "repeat":
      return <RepeatFields draft={draft} step={step} set={set} />;
    case "together":
      return <Together draft={draft} path={path} calls={step.calls ?? []} />;
    case "model":
      return <ModelFields step={step} set={set} />;
    case "wait":
      return <WaitFields step={step} set={set} />;
    case "decision":
      return <ConditionFields when={step.when} onChange={(when) => set("when", when)} />;
    case "end":
      return (
        <Field label="Answer">
          <Textarea value={step.answer ?? ""} onChange={(event) => set("answer", event.target.value)} />
        </Field>
      );
  }
}
