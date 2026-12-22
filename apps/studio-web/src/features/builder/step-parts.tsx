"use client";

import { Copy, Plus, X } from "lucide-react";
import { toast } from "sonner";
import { valuesFor } from "./steps";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input, Select, Textarea } from "@/components/ui/form";
import type { FieldKind, Step } from "@/lib/types";

export type SetPart = (name: keyof Step, value: unknown) => void;

const FIELD_WORDS: Record<FieldKind, string> = {
  text: "Text",
  number: "Number",
  yes_no: "Yes or no",
  list: "List of texts",
};

/** What a model writes: one text, or named values that later steps can decide with. */
export function ModelFields({ step, set }: { step: Step; set: SetPart }) {
  const fields = Object.entries(step.fields ?? {});
  const save = (next: [string, FieldKind][]) => set("fields", Object.fromEntries(next));
  const add = () => {
    let number = fields.length + 1;
    while (step.fields?.[`value_${number}`]) number++;
    save([...fields, [`value_${number}`, "text"]]);
  };
  return (
    <>
      <Field label="What to write">
        <Textarea
          className="min-h-32"
          value={step.prompt ?? ""}
          onChange={(event) => set("prompt", event.target.value)}
        />
      </Field>
      <Checkbox
        label="Give named values instead of a text"
        checked={!!step.fields}
        onChange={(event) => set("fields", event.target.checked ? { result: "text" } : undefined)}
      />
      {step.fields && (
        <div className="space-y-2">
          {fields.map(([name, kind], at) => (
            <div key={at} className="flex gap-1.5">
              <Input
                aria-label={`Name of value ${at + 1}`}
                className="min-w-0 flex-1 font-mono text-xs"
                value={name}
                onChange={(event) => {
                  const next = event.target.value;
                  if (next in (step.fields ?? {})) return;
                  save(fields.map((old, other) => (other === at ? [next, kind] : old)));
                }}
              />
              <Select
                aria-label={`Kind of value ${at + 1}`}
                className="w-32"
                value={kind}
                onChange={(event) =>
                  save(
                    fields.map((old, other) =>
                      other === at ? [name, event.target.value as FieldKind] : old,
                    ),
                  )
                }
              >
                {Object.entries(FIELD_WORDS).map(([key, words]) => (
                  <option key={key} value={key}>
                    {words}
                  </option>
                ))}
              </Select>
              <Button
                look="quiet"
                className="px-2"
                aria-label={`Remove value ${at + 1}`}
                disabled={fields.length === 1}
                onClick={() => save(fields.filter((_, other) => other !== at))}
              >
                <X className="size-4" aria-hidden />
              </Button>
            </div>
          ))}
          <Button small onClick={add}>
            <Plus className="size-3.5" aria-hidden /> Add a value
          </Button>
        </div>
      )}
    </>
  );
}

const UNITS = { minutes: 1, hours: 60, days: 1440 };
type Unit = keyof typeof UNITS;

/** A time in the largest unit that fits, or a value from before. */
export function WaitFields({ step, set }: { step: Step; set: SetPart }) {
  const minutes = step.minutes ?? 60;
  if (typeof minutes === "string") {
    return (
      <Field label="How many minutes">
        <Input
          className="font-mono text-xs"
          value={minutes}
          onChange={(event) => set("minutes", event.target.value)}
        />
      </Field>
    );
  }
  const unit: Unit = minutes % 1440 === 0 ? "days" : minutes % 60 === 0 ? "hours" : "minutes";
  const save = (amount: number, next: Unit) =>
    set("minutes", Math.min(43_200, Math.max(1, Math.round(amount * UNITS[next]))));
  return (
    <>
      <div className="flex items-end gap-1.5">
        <div className="flex-1">
          <Field label="How long">
            <Input
              type="number"
              min={1}
              value={minutes / UNITS[unit]}
              onChange={(event) => save(event.target.valueAsNumber || 1, unit)}
            />
          </Field>
        </div>
        <Select
          aria-label="Unit"
          className="w-32"
          value={unit}
          onChange={(event) => save(minutes / UNITS[unit], event.target.value as Unit)}
        >
          {Object.keys(UNITS).map((name) => (
            <option key={name}>{name}</option>
          ))}
        </Select>
      </div>
      <p className="text-xs text-muted">Up to 30 days. A test does not wait.</p>
      <Button small look="quiet" onClick={() => set("minutes", "{{input.minutes}}")}>
        Use a value from before instead
      </Button>
    </>
  );
}

/** Shows what this step can use. A click copies it, ready to paste into any box. */
export function ValuesFromBefore({ steps, index }: { steps: Step[]; index: number }) {
  const values = valuesFor(steps, index).map((value) => `{{${value}}}`);
  const copy = (value: string) =>
    navigator.clipboard.writeText(value).then(
      () => toast.success(`Copied ${value}`),
      () => toast.error("Your browser did not allow the copy"),
    );
  return (
    <details className="rounded-md border border-line px-3 py-2">
      <summary className="cursor-pointer text-xs font-medium text-muted">
        Values that you can use here
      </summary>
      <p className="mt-2 text-xs text-muted">Click to copy. Put the real name in the place of “field”.</p>
      <ul className="mt-1 space-y-1">
        {values.map((value) => (
          <li key={value}>
            <button
              type="button"
              onClick={() => void copy(value)}
              className="flex w-full cursor-pointer items-center gap-2 rounded px-1 py-0.5 text-left font-mono text-xs hover:bg-sunken"
            >
              <Copy className="size-3 shrink-0 text-muted" aria-hidden />
              <span className="truncate">{value}</span>
            </button>
          </li>
        ))}
      </ul>
    </details>
  );
}
