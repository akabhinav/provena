"use client";

import { Plus, X } from "lucide-react";
import { newRights } from "./step-calls";
import type { SetPart } from "./step-parts";
import type { Draft } from "./use-draft";
import { Button } from "@/components/ui/button";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import type { AgentSummary, Step, StepCall } from "@/lib/types";
import { useRead } from "@/lib/use-api";

interface VoteProps {
  draft: Draft;
  path: string;
  step: Step;
  set: SetPart;
}

/** One question, the choices, and the agents that answer it without seeing each other. */
export function VoteFields({ draft, path, step, set }: VoteProps) {
  const calls = step.calls ?? [];
  const add = () => {
    let number = calls.length + 1;
    while (calls.some((call) => call.name === `voter_${number}`)) number++;
    draft.edit({ kind: "add", path: `${path}/calls`, value: { name: `voter_${number}` } });
  };
  return (
    <>
      <Field label="The question" hint="Give every fact that they need. They see nothing else.">
        <Textarea value={step.prompt ?? ""} onChange={(event) => set("prompt", event.target.value)} />
      </Field>
      <Field label="Choices" hint="One on each line.">
        <Textarea
          className="min-h-20"
          value={(step.choices ?? []).join("\n")}
          onChange={(event) => set("choices", event.target.value.split("\n"))}
          onBlur={() => set("choices", clean(step.choices))}
        />
      </Field>
      {calls.map((call, at) => (
        <Voter key={at} draft={draft} path={`${path}/calls/${at}`} call={call} number={at + 1} />
      ))}
      <Button small disabled={calls.length >= 5} onClick={add}>
        <Plus className="size-3.5" aria-hidden /> Add an agent
      </Button>
      <Field label="Votes that a choice needs" hint="Otherwise nobody wins, and “winner” stays empty.">
        <Input
          type="number"
          min={1}
          max={Math.max(1, calls.length)}
          placeholder={`More than half: ${Math.floor(calls.length / 2) + 1}`}
          value={step.need ?? ""}
          onChange={(event) => set("need", event.target.valueAsNumber || undefined)}
        />
      </Field>
    </>
  );
}

function Voter({
  draft,
  path,
  call,
  number,
}: {
  draft: Draft;
  path: string;
  call: StepCall;
  number: number;
}) {
  const agents = useRead<AgentSummary[]>("studio", "agents").data ?? [];
  const choose = (name: string) =>
    draft.edit(
      { kind: "set", path: `${path}/agent`, value: name },
      ...newRights(draft.spec, `agent:${name}`, { tools: [], agents }),
    );
  return (
    <fieldset className="space-y-3 rounded-md border border-line p-3">
      <legend className="px-1 text-xs font-medium text-muted">Agent {number}</legend>
      <div className="flex gap-1.5">
        <Select
          aria-label={`Agent ${number}`}
          className="min-w-0 flex-1"
          value={call.agent ?? ""}
          onChange={(event) => choose(event.target.value)}
        >
          <option value="" disabled>
            Choose
          </option>
          {agents
            .filter((agent) => agent.shortName !== draft.spec.id)
            .map((agent) => (
              <option key={agent.agentId} value={agent.shortName}>
                {agent.name}
              </option>
            ))}
        </Select>
        <Button
          look="quiet"
          aria-label={`Remove agent ${number}`}
          onClick={() => draft.edit({ kind: "remove", path })}
        >
          <X className="size-4" aria-hidden />
        </Button>
      </div>
      <Field label="Its side of the question" hint="Not needed. For example: look only at the risk.">
        <Input
          value={call.prompt ?? ""}
          onChange={(event) => draft.set(`${path}/prompt`, event.target.value || undefined)}
        />
      </Field>
    </fieldset>
  );
}

function clean(choices: string[] = []): string[] {
  return [...new Set(choices.map((choice) => choice.trim()).filter(Boolean))];
}
