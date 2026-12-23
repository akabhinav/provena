"use client";

import { useState } from "react";
import { Plus, X } from "lucide-react";
import { firstGrant, readValue } from "./steps";
import type { Draft } from "./use-draft";
import { Button } from "@/components/ui/button";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import type { AgentSpec, AgentSummary, SpecChange, StepCall, Tool } from "@/lib/types";
import { useRead } from "@/lib/use-api";

interface CallProps {
  draft: Draft;
  /** Where this call stands in the spec, such as /steps/2 or /steps/2/calls/0. */
  path: string;
  call: Omit<StepCall, "name">;
  kinds?: ("tool" | "agent")[];
}

/** Chooses a tool or an agent and what it gets. What the workflow does not have yet is added to it. */
export function CallFields({ draft, path, call, kinds = ["tool", "agent"] }: CallProps) {
  const tools = useRead<Tool[]>("tools", "tools").data ?? [];
  const agents = useRead<AgentSummary[]>("studio", "agents").data ?? [];
  const { spec } = draft;
  const others = agents.filter((agent) => agent.shortName !== spec.id);
  const choose = (choice: string) => {
    const [kind, name = ""] = choice.split(":");
    draft.edit(
      ...withoutOld(call, path, kind === "agent" ? ["tool", "arguments"] : ["agent", "prompt"]),
      { kind: "set", path: `${path}/${kind}`, value: name },
      ...newRights(spec, choice, { tools, agents }),
    );
  };
  return (
    <>
      <CallChoice draft={draft} call={call} kinds={kinds} tools={tools} agents={others} onChoose={choose} />
      {call.agent && (
        <Field label="Its task" hint="Give it every fact that it needs. It sees nothing else.">
          <Textarea
            value={call.prompt ?? ""}
            onChange={(event) => draft.set(`${path}/prompt`, event.target.value)}
          />
        </Field>
      )}
      {call.tool && (
        <Values
          key={call.tool}
          name={call.tool}
          tool={tools.find((tool) => tool.name === call.tool)}
          isSearch={call.tool === SEARCH}
          values={call.arguments ?? {}}
          onChange={(values) => draft.set(`${path}/arguments`, values)}
        />
      )}
    </>
  );
}

interface ChoiceProps extends Required<Pick<CallProps, "draft" | "call" | "kinds">> {
  tools: Tool[];
  agents: AgentSummary[];
  onChoose: (choice: string) => void;
}

function CallChoice({ draft, call, kinds, tools, agents, onChoose }: ChoiceProps) {
  const { spec } = draft;
  const names = [
    ...new Set([...tools.map((tool) => tool.name), ...(spec.tools ?? []).map((tool) => tool.name)]),
  ];
  return (
    <Field label={kinds.length > 1 ? "Tool or agent" : kinds[0] === "tool" ? "Tool" : "Agent"}>
      <Select
        value={call.agent ? `agent:${call.agent}` : call.tool ? `tool:${call.tool}` : ""}
        onChange={(event) => onChoose(event.target.value)}
      >
        <option value="" disabled>
          Choose
        </option>
        {kinds.includes("tool") && (
          <optgroup label="Tools">
            {names.map((name) => (
              <option key={name} value={`tool:${name}`}>
                {name}
              </option>
            ))}
            {!!spec.memory && <option value="tool:memory.search">Look into the memory</option>}
            {!!spec.memory && <option value="tool:memory.save">Remember something</option>}
            {!!spec.knowledge?.length && <option value={`tool:${SEARCH}`}>Search the documents</option>}
          </optgroup>
        )}
        {kinds.includes("agent") && (
          <optgroup label="Agents">
            {agents.map((agent) => (
              <option key={agent.agentId} value={`agent:${agent.shortName}`}>
                {agent.name}
              </option>
            ))}
          </optgroup>
        )}
      </Select>
    </Field>
  );
}

type OldPart = "tool" | "arguments" | "agent" | "prompt";

function withoutOld(call: CallProps["call"], path: string, parts: OldPart[]): SpecChange[] {
  return parts.filter((part) => part in call).map((part) => ({ kind: "remove", path: `${path}/${part}` }));
}

/** A workflow may use only what it was given, so choosing something new also gives it that. */
export function newRights(
  spec: AgentSpec,
  choice: string,
  { tools, agents }: { tools: Tool[]; agents: AgentSummary[] },
): SpecChange[] {
  const [kind, name = ""] = choice.split(":");
  if (kind === "agent") {
    if (spec.team?.some((member) => member.agent === name)) return [];
    const purpose = agents.find((agent) => agent.shortName === name)?.name ?? name;
    return [{ kind: "add", path: "/team", value: { agent: name, purpose } }];
  }
  if (name === SEARCH || name in MEMORY_FIELDS || spec.tools?.some((tool) => tool.name === name)) return [];
  const risk = tools.find((tool) => tool.name === name)?.risk;
  return [{ kind: "add", path: "/tools", value: firstGrant(name, risk) }];
}

const SEARCH = "knowledge.search";
const MEMORY_FIELDS: Record<string, Record<string, { type: string; description: string }>> = {
  "memory.search": { query: { type: "string", description: "What to look for" } },
  "memory.save": {
    kind: { type: "string", description: "facts or lessons" },
    text: { type: "string", description: "One thing that is true or useful next time" },
  },
};
const SEARCH_FIELDS = { query: { type: "string", description: "What to look for" } };

interface ValuesProps {
  name: string;
  tool?: Tool;
  isSearch: boolean;
  values: Record<string, unknown>;
  onChange: (values: Record<string, unknown>) => void;
}

/** One box for each value of a tool. A tool that we do not know gets a box for JSON. */
function Values({ name, tool, isSearch, values, onChange }: ValuesProps) {
  const known = isSearch ? SEARCH_FIELDS : (MEMORY_FIELDS[name] ?? tool?.inputSchema.properties);
  if (!known || Object.values(values).some((value) => typeof value === "object")) {
    return <JsonValues values={values} onChange={onChange} />;
  }
  return Object.entries(known).map(([field, { type, description }]) => (
    <Field key={field} label={field.replaceAll("_", " ")} hint={description}>
      <Input
        className="font-mono text-xs"
        value={values[field] === undefined ? "" : String(values[field])}
        onChange={(event) => {
          const text = event.target.value;
          const others = Object.entries(values).filter(([other]) => other !== field);
          const own = text === "" ? [] : [[field, readValue(text, type)]];
          onChange(Object.fromEntries([...others, ...own]));
        }}
      />
    </Field>
  ));
}

function JsonValues({ values, onChange }: Pick<ValuesProps, "values" | "onChange">) {
  const [text, setText] = useState(JSON.stringify(values, null, 2));
  const [isBroken, setBroken] = useState(false);
  const change = (next: string) => {
    setText(next);
    try {
      onChange(JSON.parse(next));
      setBroken(false);
    } catch {
      setBroken(true);
    }
  };
  return (
    <Field label="Values" hint={isBroken ? "This is not valid JSON yet, so it is not saved." : undefined}>
      <Textarea
        className="min-h-28 font-mono text-xs"
        aria-invalid={isBroken}
        value={text}
        onChange={(event) => change(event.target.value)}
      />
    </Field>
  );
}

/** The parts of a step that run at the same time. */
export function Together({ draft, path, calls }: { draft: Draft; path: string; calls: StepCall[] }) {
  const add = () => {
    let number = calls.length + 1;
    while (calls.some((call) => call.name === `part_${number}`)) number++;
    draft.edit({ kind: "add", path: `${path}/calls`, value: { name: `part_${number}` } });
  };
  return (
    <div className="space-y-3">
      {calls.map((call, at) => (
        <fieldset key={at} className="space-y-3 rounded-md border border-line p-3">
          <legend className="px-1 text-xs font-medium text-muted">Part {at + 1}</legend>
          <div className="flex items-end gap-1.5">
            <div className="flex-1">
              <Field label="Short name">
                <Input
                  className="font-mono"
                  value={call.name}
                  onChange={(event) => draft.set(`${path}/calls/${at}/name`, event.target.value)}
                />
              </Field>
            </div>
            <Button
              look="quiet"
              aria-label={`Remove part ${at + 1}`}
              onClick={() => draft.edit({ kind: "remove", path: `${path}/calls/${at}` })}
            >
              <X className="size-4" aria-hidden />
            </Button>
          </div>
          <CallFields draft={draft} path={`${path}/calls/${at}`} call={call} />
        </fieldset>
      ))}
      <Button small disabled={calls.length >= 10} onClick={add}>
        <Plus className="size-3.5" aria-hidden /> Add a part
      </Button>
    </div>
  );
}
