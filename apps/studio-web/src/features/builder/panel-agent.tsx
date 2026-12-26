"use client";

import { Plus } from "lucide-react";
import { AddHelper } from "./add-helper";
import type { PanelProps } from "./panel";
import { ShortRules } from "./short-rules";
import { WriteBetter } from "./write-better";
import { addStep } from "./steps";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input, Select, Textarea } from "@/components/ui/form";
import type { StepKind, Tier } from "@/lib/types";
import { STEP_WORDS, TIER_WORDS } from "@/lib/words";

export function PanelTitle({ title, text }: { title: string; text?: string }) {
  return (
    <div>
      <h2 className="text-base font-semibold">{title}</h2>
      {text && <p className="text-muted">{text}</p>}
    </div>
  );
}

export function AgentPanel({ draft, onSelect }: PanelProps) {
  const { spec, set } = draft;
  return (
    <>
      <PanelTitle title="The agent" />
      <Field label="Name">
        <Input value={spec.name} maxLength={80} onChange={(event) => set("/name", event.target.value)} />
      </Field>
      <Field label="What it does, and what it must never do" hint="Write as you would to a new colleague.">
        <Textarea
          className="min-h-44"
          value={spec.role}
          onChange={(event) => set("/role", event.target.value)}
        />
      </Field>
      <WriteBetter draft={draft} />
      <ShortRules
        title="Always do this"
        placeholder="Answer in the language of the customer"
        rules={spec.guardrails?.always ?? []}
        onChange={(rules) => set("/guardrails/always", rules)}
      />
      <ShortRules
        title="Never do this"
        placeholder="Promise a delivery date"
        rules={spec.guardrails?.never ?? []}
        onChange={(rules) => set("/guardrails/never", rules)}
      />
      <Field label="Model">
        <TierSelect value={spec.model.tier} onChange={(tier) => set("/model/tier", tier)} />
      </Field>
      <Field
        label="If that model does not answer"
        hint="Your tests run on this one too, so it is ready when needed."
      >
        <TierSelect value={spec.model.fallback} withNone onChange={(tier) => set("/model/fallback", tier)} />
      </Field>
      {spec.type === "workflow" && <AddStep draft={draft} onSelect={onSelect} />}
      <AddHelper draft={draft} onSelect={onSelect} />
    </>
  );
}

function TierSelect({
  value,
  withNone,
  onChange,
}: {
  value?: Tier;
  withNone?: boolean;
  onChange: (tier?: Tier) => void;
}) {
  return (
    <Select
      value={value ?? ""}
      onChange={(event) => onChange((event.target.value || undefined) as Tier | undefined)}
    >
      {withNone && <option value="">Stop and try again later</option>}
      {(Object.keys(TIER_WORDS) as Tier[]).map((tier) => (
        <option key={tier} value={tier}>
          {TIER_WORDS[tier]}
        </option>
      ))}
    </Select>
  );
}

export type AddProps = Pick<PanelProps, "draft" | "onSelect">;

/** Behind a step, the new one takes its place in the line. Otherwise it stands alone at first. */
export function AddStep({ draft, after, onSelect }: AddProps & { after?: number }) {
  const steps = draft.spec.steps ?? [];
  const add = (kind: StepKind) => {
    draft.edit(...addStep(steps, kind, after));
    onSelect(`steps/${steps.length}`);
  };
  return (
    <div>
      <p className="mb-1 text-xs font-medium text-muted">
        {after === undefined ? "Add a step" : "Add a step after this one"}
      </p>
      <div className="grid grid-cols-2 gap-2">
        {(Object.keys(STEP_WORDS) as StepKind[]).map((kind) => (
          <Button key={kind} small className="justify-start" onClick={() => add(kind)}>
            <Plus className="size-3.5" aria-hidden /> {STEP_WORDS[kind]}
          </Button>
        ))}
      </div>
    </div>
  );
}

export function StartPanel({ draft }: PanelProps) {
  const { spec, set } = draft;
  if (spec.type !== "watcher") {
    return (
      <>
        <PanelTitle
          title="How it starts"
          text="People start it here. Apps, email and Slack can start it too: see Channels."
        />
        <Checkbox
          label="Watch for hidden orders in texts from outside"
          checked={spec.guardrails?.input?.includes("prompt-injection") ?? false}
          onChange={(event) => set("/guardrails/input", event.target.checked ? ["prompt-injection"] : [])}
        />
      </>
    );
  }
  return (
    <>
      <PanelTitle title="Schedule" text="It runs at these times, in UTC. It never runs twice at once." />
      <Field
        label="When (minute, hour, day, month, weekday)"
        hint="30 3 * * 1-5 means 03:30 UTC from Monday to Friday."
      >
        <Input
          className="font-mono"
          value={spec.watch?.schedule ?? ""}
          onChange={(event) => set("/watch/schedule", event.target.value)}
        />
      </Field>
      <Field label="What to look for">
        <Textarea
          value={spec.watch?.instruction ?? ""}
          onChange={(event) => set("/watch/instruction", event.target.value)}
        />
      </Field>
    </>
  );
}

const LIMITS = [
  { path: "/limits/steps", label: "Steps", read: "steps" },
  { path: "/limits/minutes", label: "Minutes", read: "minutes" },
  { path: "/limits/tokens", label: "Tokens", read: "tokens" },
] as const;

export function FinishPanel({ draft }: PanelProps) {
  const { spec, set } = draft;
  const output = spec.guardrails?.output ?? [];
  const toggle = (name: string, isOn: boolean) =>
    set("/guardrails/output", isOn ? [...output, name] : output.filter((other) => other !== name));
  return (
    <>
      <PanelTitle title="Checks and limits" text="A run that reaches a limit stops and tells a person." />
      <div className="grid grid-cols-2 gap-3">
        {LIMITS.map(({ path, label, read }) => (
          <Field key={path} label={label}>
            <Input
              type="number"
              min={1}
              value={spec.limits[read]}
              onChange={(event) => set(path, event.target.valueAsNumber || 1)}
            />
          </Field>
        ))}
        <Field label={`Cost of a run, ${spec.limits.cost.currency}`}>
          <Input
            type="number"
            min={0}
            step="any"
            value={spec.limits.cost.amount}
            onChange={(event) => set("/limits/cost/amount", event.target.valueAsNumber || 0)}
          />
        </Field>
      </div>
      <Checkbox
        label="Every fact needs a source"
        checked={output.includes("must-cite-source")}
        onChange={(event) => toggle("must-cite-source", event.target.checked)}
      />
      <Checkbox
        label="Remove personal data from answers"
        checked={output.includes("no-personal-data")}
        onChange={(event) => toggle("no-personal-data", event.target.checked)}
      />
      {spec.type !== "workflow" && (
        <div>
          <Checkbox
            label="A second model reads each answer first"
            checked={output.includes("answer-check")}
            onChange={(event) => toggle("answer-check", event.target.checked)}
          />
          <p className="pl-6 text-xs text-muted">
            It stops insults, unfair answers and everything against your rules. The agent then writes a better
            one. An answer comes a little later, and whole.
          </p>
        </div>
      )}
      <div className="grid grid-cols-2 gap-3">
        <Field label="Runs for each test case">
          <Input
            type="number"
            min={1}
            max={20}
            value={spec.release?.runs_per_case ?? 3}
            onChange={(event) => set("/release/runs_per_case", event.target.valueAsNumber || 1)}
          />
        </Field>
        <Field label="Share that must pass, %">
          <Input
            type="number"
            min={0}
            max={100}
            value={Math.round((spec.release?.min_score ?? 0.9) * 100)}
            onChange={(event) => set("/release/min_score", (event.target.valueAsNumber || 0) / 100)}
          />
        </Field>
      </div>
    </>
  );
}
