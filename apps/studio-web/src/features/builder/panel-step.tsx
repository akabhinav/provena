"use client";

import type { PanelProps } from "./panel";
import { AddStep, PanelTitle } from "./panel-agent";
import { Remove } from "./panel-helpers";
import { CallFields, Together } from "./step-calls";
import { ConditionFields } from "./step-condition";
import { ModelFields, ValuesFromBefore, WaitFields, type SetPart } from "./step-parts";
import { CAN_FAIL, removeStep, renameStep } from "./steps";
import type { Draft } from "./use-draft";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import type { Step } from "@/lib/types";
import { STEP_WORDS } from "@/lib/words";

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
          label={step.kind === "decision" ? "If yes" : "Then"}
          steps={steps}
          self={step}
          value={step.next}
          onChange={(id) => set("next", id)}
        />
      )}
      {step.kind === "decision" && (
        <NextStep
          label="If no"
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
      return (
        <>
          <Field label="The list" hint="A list from before, such as {{steps.find.invoices}}.">
            <Input
              className="font-mono text-xs"
              value={step.items ?? ""}
              onChange={(event) => set("items", event.target.value)}
            />
          </Field>
          <CallFields draft={draft} path={path} call={step} />
        </>
      );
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

interface NextProps {
  label: string;
  none?: string;
  steps: Step[];
  self: Step;
  value?: string;
  onChange: (id?: string) => void;
}

function NextStep({ label, none = "Choose a step", steps, self, value, onChange }: NextProps) {
  return (
    <Field label={label}>
      <Select value={value ?? ""} onChange={(event) => onChange(event.target.value || undefined)}>
        <option value="">{none}</option>
        {steps
          .filter((step) => step.id !== self.id)
          .map((step) => (
            <option key={step.id} value={step.id}>
              {step.title ?? step.id}
            </option>
          ))}
      </Select>
    </Field>
  );
}
