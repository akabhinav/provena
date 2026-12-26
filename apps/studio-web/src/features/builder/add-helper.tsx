"use client";

import type { AddProps } from "./panel-agent";
import { FIRST_SKILL } from "./panel-skill";
import { firstGrant } from "./steps";
import { Field, Select } from "@/components/ui/form";
import type { AgentSummary, Collection, Tool } from "@/lib/types";
import { useRead } from "@/lib/use-api";

/** Adds a tool, documents or another agent. A new tool starts as careful as possible. */
export function AddHelper({ draft, onSelect }: AddProps) {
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
      const risk = tools.find((tool) => tool.name === name)?.risk;
      edit({ kind: "add", path: "/tools", value: firstGrant(name, risk) });
      onSelect(`tools/${spec.tools?.length ?? 0}`);
    } else if (group === "memory") {
      edit({ kind: "set", path: "/memory", value: { kinds: ["facts", "lessons"] } });
      onSelect("memory");
    } else if (group === "skill") {
      edit({ kind: "add", path: "/skills", value: FIRST_SKILL });
      onSelect(`skills/${spec.skills?.length ?? 0}`);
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
    ...(spec.type === "team" || spec.type === "workflow"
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
        {!spec.memory && <option value="memory">Memory, for what it learns</option>}
        {spec.type !== "workflow" && spec.type !== "custom" && (
          <option value="skill">Skill, for one kind of work</option>
        )}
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
