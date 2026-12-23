"use client";

import { CallFields } from "./step-calls";
import { ConditionFields } from "./step-condition";
import type { SetPart } from "./step-parts";
import type { Draft } from "./use-draft";
import { Field, Input, Select } from "@/components/ui/form";
import type { Step } from "@/lib/types";

interface FieldProps {
  draft: Draft;
  step: Step;
  set: SetPart;
}

/** The same action for each item of a list. */
export function EachFields({ draft, path, step, set }: FieldProps & { path: string }) {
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
}

/** Goes back until something is true, and gives up after the last round. */
export function RepeatFields({ draft, step, set }: FieldProps) {
  return (
    <>
      <p className="text-xs text-muted">It is good when this is true. Until then the steps run again.</p>
      <ConditionFields when={step.when} onChange={(when) => set("when", when)} />
      <NextStep
        label="Go back to"
        steps={draft.spec.steps ?? []}
        self={step}
        value={step.back_to}
        onChange={(id) => set("back_to", id)}
      />
      <Field label="Rounds at most" hint="The first one counts too.">
        <Input
          type="number"
          min={2}
          max={20}
          value={step.times ?? 3}
          onChange={(event) => set("times", Math.min(20, Math.max(2, event.target.valueAsNumber || 2)))}
        />
      </Field>
    </>
  );
}

interface NextProps {
  label: string;
  none?: string;
  steps: Step[];
  self: Step;
  value?: string;
  onChange: (id?: string) => void;
}

export function NextStep({ label, none = "Choose a step", steps, self, value, onChange }: NextProps) {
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
