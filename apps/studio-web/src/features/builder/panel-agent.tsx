"use client";

import { Plus } from "lucide-react";
import type { PanelProps } from "./panel";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input, Select, Textarea } from "@/components/ui/form";
import type { AgentSummary, Collection, Step, Tier, Tool } from "@/lib/types";
import { TIER_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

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
      <Field label="Model">
        <TierSelect value={spec.model.tier} onChange={(tier) => set("/model/tier", tier)} />
      </Field>
      <Field
        label="If that model does not answer"
        hint="Your tests run on this one too, so it is ready when needed."
      >
        <TierSelect value={spec.model.fallback} withNone onChange={(tier) => set("/model/fallback", tier)} />
      </Field>
      {spec.type === "workflow" ? (
        <AddStep draft={draft} onSelect={onSelect} />
      ) : (
        <AddHelper draft={draft} onSelect={onSelect} />
      )}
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

type AddProps = Pick<PanelProps, "draft" | "onSelect">;

/** Adds a tool, documents or another agent. A new tool starts as careful as possible. */
function AddHelper({ draft, onSelect }: AddProps) {
  const { spec, edit } = draft;
  const tools = useRead<Tool[]>("tools", "tools").data ?? [];
  const collections = useRead<Collection[]>("knowledge", "collections").data ?? [];
  const agents = useRead<AgentSummary[]>("studio", "agents").data ?? [];
  const used = new Set([
    ...(spec.tools ?? []).map((tool) => tool.name),
    ...(spec.knowledge ?? []),
    ...(spec.team ?? []).map((m) => m.agent),
  ]);
  const add = (choice: string) => {
    const [group, name = ""] = choice.split(":");
    if (group === "tool") {
      const isRead = tools.find((tool) => tool.name === name)?.risk === "read";
      const grant = isRead
        ? { name, autonomy: "act" }
        : { name, autonomy: "ask_first", approver: "role:manager" };
      edit({ kind: "add", path: "/tools", value: grant });
      onSelect(`tools/${spec.tools?.length ?? 0}`);
    } else if (group === "knowledge") {
      edit({ kind: "add", path: "/knowledge", value: name });
      onSelect("knowledge");
    } else {
      edit({
        kind: "add",
        path: "/team",
        value: { agent: name, purpose: "Say what this agent is good for" },
      });
      onSelect(`team/${spec.team?.length ?? 0}`);
    }
  };
  const groups = [
    { group: "tool", title: "Tools", names: tools.map((tool) => tool.name) },
    { group: "knowledge", title: "Knowledge", names: collections.map((collection) => collection.name) },
    ...(spec.type === "team"
      ? [
          {
            group: "team",
            title: "Agents",
            names: agents.map((agent) => agent.shortName).filter((name) => name !== spec.id),
          },
        ]
      : []),
  ];
  return (
    <Field label="Add something that it can use">
      <Select value="" onChange={(event) => add(event.target.value)}>
        <option value="" disabled>
          Choose
        </option>
        {groups.map(({ group, title, names }) => (
          <optgroup key={group} label={title}>
            {names
              .filter((name) => !used.has(name))
              .map((name) => (
                <option key={name} value={`${group}:${name}`}>
                  {name}
                </option>
              ))}
          </optgroup>
        ))}
      </Select>
    </Field>
  );
}

const NEW_STEPS: { kind: Step["kind"]; title: string }[] = [
  { kind: "tool", title: "Use a tool" },
  { kind: "model", title: "Let a model write" },
  { kind: "decision", title: "Decide" },
  { kind: "end", title: "End" },
];

export function AddStep({ draft, onSelect }: AddProps) {
  const steps = draft.spec.steps ?? [];
  const add = ({ kind, title }: { kind: Step["kind"]; title: string }) => {
    let number = steps.length + 1;
    while (steps.some((step) => step.id === `step_${number}`)) number++;
    draft.edit({ kind: "add", path: "/steps", value: { id: `step_${number}`, kind, title } });
    onSelect(`steps/${steps.length}`);
  };
  return (
    <div>
      <p className="mb-1 text-xs font-medium text-muted">Add a step</p>
      <div className="grid grid-cols-2 gap-2">
        {NEW_STEPS.map((step) => (
          <Button key={step.kind} small onClick={() => add(step)}>
            <Plus className="size-3.5" aria-hidden /> {step.title}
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
