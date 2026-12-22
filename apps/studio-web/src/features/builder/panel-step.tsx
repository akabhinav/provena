"use client";

import { useState } from "react";
import type { PanelProps } from "./panel";
import { AddStep, PanelTitle } from "./panel-agent";
import { Remove } from "./panel-helpers";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import type { Step } from "@/lib/types";

const KIND_TITLES = { tool: "Use a tool", model: "Let a model write", decision: "Decide", end: "End" };
const HINT = "Use {{input.field}} or {{steps.name.field}} for values from before.";

export function StepPanel({ draft, index, onSelect }: PanelProps) {
  const steps = draft.spec.steps ?? [];
  const step = steps[index];
  if (!step) return null;
  const path = `/steps/${index}`;
  const set = (name: keyof Step, value: unknown) => draft.set(`${path}/${name}`, value);
  return (
    <>
      <PanelTitle title={KIND_TITLES[step.kind]} />
      <Field label="Title">
        <Input value={step.title ?? ""} onChange={(event) => set("title", event.target.value)} />
      </Field>
      <Field label="Short name" hint="Later steps use this name to read the result.">
        <Input className="font-mono" value={step.id} onChange={(event) => set("id", event.target.value)} />
      </Field>
      {step.kind === "tool" && (
        <ToolFields step={step} tools={(draft.spec.tools ?? []).map((tool) => tool.name)} set={set} />
      )}
      {step.kind === "model" && (
        <Field label="What to write" hint={HINT}>
          <Textarea value={step.prompt ?? ""} onChange={(event) => set("prompt", event.target.value)} />
        </Field>
      )}
      {step.kind === "decision" && <Condition step={step} set={set} />}
      {step.kind === "end" && (
        <Field label="Answer" hint={HINT}>
          <Textarea value={step.answer ?? ""} onChange={(event) => set("answer", event.target.value)} />
        </Field>
      )}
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
      <AddStep draft={draft} onSelect={onSelect} />
      <Remove
        what="this step"
        onClick={() => {
          draft.edit({ kind: "remove", path });
          onSelect("agent");
        }}
      />
    </>
  );
}

type FieldsProps = { step: Step; set: (name: keyof Step, value: unknown) => void };

function ToolFields({ step, tools, set }: FieldsProps & { tools: string[] }) {
  const [text, setText] = useState(JSON.stringify(step.arguments ?? {}, null, 2));
  const [isBroken, setBroken] = useState(false);
  const change = (next: string) => {
    setText(next);
    try {
      set("arguments", JSON.parse(next));
      setBroken(false);
    } catch {
      setBroken(true);
    }
  };
  return (
    <>
      <Field label="Tool">
        <Select value={step.tool ?? ""} onChange={(event) => set("tool", event.target.value)}>
          <option value="">Choose</option>
          {tools.map((name) => (
            <option key={name}>{name}</option>
          ))}
        </Select>
      </Field>
      <Field label="Values" hint={isBroken ? "This is not valid JSON yet, so it is not saved." : HINT}>
        <Textarea
          className="min-h-28 font-mono text-xs"
          aria-invalid={isBroken}
          value={text}
          onChange={(event) => change(event.target.value)}
        />
      </Field>
    </>
  );
}

function Condition({ step, set }: FieldsProps) {
  const when = step.when ?? { left: "", is: "equal", right: "" };
  const change = (part: object) => set("when", { ...when, ...part });
  return (
    <div className="space-y-2">
      <Field label="Is this value" hint={HINT}>
        <Input
          className="font-mono text-xs"
          value={String(when.left)}
          onChange={(event) => change({ left: event.target.value })}
        />
      </Field>
      <Select
        aria-label="Comparison"
        value={when.is}
        onChange={(event) => change({ is: event.target.value })}
      >
        <option value="equal">equal to</option>
        <option value="not_equal">different from</option>
        <option value="more_than">more than</option>
        <option value="less_than">less than</option>
      </Select>
      <Input
        aria-label="Other value"
        className="font-mono text-xs"
        value={String(when.right)}
        onChange={(event) => change({ right: event.target.value })}
      />
    </div>
  );
}

interface NextProps {
  label: string;
  steps: Step[];
  self: Step;
  value?: string;
  onChange: (id?: string) => void;
}

function NextStep({ label, steps, self, value, onChange }: NextProps) {
  return (
    <Field label={label}>
      <Select value={value ?? ""} onChange={(event) => onChange(event.target.value || undefined)}>
        <option value="">Choose a step</option>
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
