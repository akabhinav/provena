"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import type { PanelProps } from "./panel";
import { PanelTitle } from "./panel-agent";
import { Remove } from "./panel-helpers";
import { Checkbox, Field, Input, Textarea } from "@/components/ui/form";
import type { MemoryKind } from "@/lib/memory";
import { MEMORY_WORDS } from "@/lib/words";

/** What the agent keeps from one run to the next. The talk of one person never reaches another. */
export function MemoryPanel({ draft, onSelect }: PanelProps) {
  const { agentId } = useParams<{ agentId: string }>();
  const { spec, set } = draft;
  const memory = spec.memory;
  if (!memory) return null;
  const toggle = (kind: MemoryKind, isOn: boolean) => {
    const kinds = isOn ? [...memory.kinds, kind] : memory.kinds.filter((other) => other !== kind);
    if (kinds.length > 0) set("/memory/kinds", kinds);
  };
  return (
    <>
      <PanelTitle
        title="Memory"
        text="Within one task or talk, every agent remembers. This is what it keeps for later."
      />
      <div className="space-y-2">
        {(Object.keys(MEMORY_WORDS) as MemoryKind[]).map((kind) => (
          <div key={kind}>
            <Checkbox
              label={MEMORY_WORDS[kind].title}
              checked={memory.kinds.includes(kind)}
              onChange={(event) => toggle(kind, event.target.checked)}
            />
            <p className="ml-6 text-xs text-muted">{MEMORY_WORDS[kind].text}</p>
          </div>
        ))}
      </div>
      <Field label="What is worth keeping">
        <Textarea
          value={memory.about ?? ""}
          placeholder="Special agreements with a customer, and mistakes to avoid"
          onChange={(event) => set("/memory/about", event.target.value || undefined)}
        />
      </Field>
      <Checkbox
        label="Share facts and lessons with other agents that share theirs"
        checked={!!memory.shared}
        onChange={(event) => set("/memory/shared", event.target.checked)}
      />
      <Field label="Forget after days" hint="Empty means never.">
        <Input
          type="number"
          min={1}
          max={3650}
          value={memory.keep_days ?? ""}
          onChange={(event) => set("/memory/keep_days", event.target.valueAsNumber || undefined)}
        />
      </Field>
      <p className="text-xs text-muted">
        See and correct it under{" "}
        <Link className="underline" href={`/agents/${agentId}/memory`}>
          Memory
        </Link>
        . A test run never uses it.
      </p>
      <Remove
        what="the memory"
        onClick={() => {
          draft.edit({ kind: "remove", path: "/memory" });
          onSelect("agent");
        }}
      />
    </>
  );
}
