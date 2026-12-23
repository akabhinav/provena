"use client";

import type { PanelProps } from "./panel";
import { PanelTitle } from "./panel-agent";
import { Remove } from "./panel-helpers";
import { Checkbox, Field, Textarea } from "@/components/ui/form";
import type { AgentSummary } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export function TeamPanel({ draft, index, onSelect }: PanelProps) {
  const member = draft.spec.team?.[index];
  const agents = useRead<AgentSummary[]>("studio", "agents").data ?? [];
  if (!member) return null;
  const path = `/team/${index}`;
  const agent = agents.find((item) => item.shortName === member.agent);
  return (
    <>
      <PanelTitle title={agent?.name ?? member.agent} text="A member never gets more rights than its lead." />
      <Field label="What it is good for" hint="The lead reads this to choose a member.">
        <Textarea
          value={member.purpose}
          onChange={(event) => draft.set(`${path}/purpose`, event.target.value)}
        />
      </Field>
      <Field label="Tools that it may use here" hint="One name on each line. Leave it empty for no tools.">
        <Textarea
          className="font-mono text-xs"
          value={(member.tools ?? []).join("\n")}
          onChange={(event) => draft.set(`${path}/tools`, event.target.value.split("\n"))}
          onBlur={() =>
            draft.set(`${path}/tools`, (member.tools ?? []).map((name) => name.trim()).filter(Boolean))
          }
        />
      </Field>
      <TalksTo draft={draft} index={index} />
      <Remove
        what="this member"
        onClick={() => {
          draft.edit({ kind: "remove", path });
          onSelect("agent");
        }}
      />
    </>
  );
}

/** Each way is opened one by one, so nobody gets messages that the builder did not expect. */
function TalksTo({ draft, index }: Pick<PanelProps, "draft" | "index">) {
  const team = draft.spec.team ?? [];
  const partners = team[index]?.talks_to ?? [];
  const others = team.map(({ agent }) => agent).filter((name) => name !== team[index]?.agent);
  if (others.length === 0) return null;
  return (
    <fieldset className="space-y-1.5">
      <legend className="mb-1 text-xs font-medium text-muted">May ask and tell things to</legend>
      {others.map((name) => (
        <Checkbox
          key={name}
          label={name}
          checked={partners.includes(name)}
          onChange={(event) =>
            draft.set(
              `/team/${index}/talks_to`,
              event.target.checked ? [...partners, name] : partners.filter((other) => other !== name),
            )
          }
        />
      ))}
      <p className="text-xs text-muted">
        A message never gives more rights. The run shows every word that they say to each other.
      </p>
    </fieldset>
  );
}
