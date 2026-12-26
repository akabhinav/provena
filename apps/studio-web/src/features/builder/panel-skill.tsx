"use client";

import type { PanelProps } from "./panel";
import { PanelTitle } from "./panel-agent";
import { Remove } from "./panel-helpers";
import { Field, Input, Textarea } from "@/components/ui/form";

export const FIRST_SKILL = {
  name: "New skill",
  when: "Say for which work the agent needs it",
  text: "Write one step in each line.",
};

/** How to do one kind of work. The agent always sees the first two fields, and reads the last when needed. */
export function SkillPanel({ draft, index, onSelect }: PanelProps) {
  const skill = draft.spec.skills?.[index];
  if (!skill) return null;
  const path = `/skills/${index}`;
  return (
    <>
      <PanelTitle
        title="Skill"
        text="How to do one kind of work. The agent reads it only when it needs it, so its prompt stays short."
      />
      <Field label="Name">
        <Input
          value={skill.name}
          maxLength={60}
          onChange={(event) => draft.set(`${path}/name`, event.target.value)}
        />
      </Field>
      <Field label="When to use it" hint="The agent decides by this line, so be exact.">
        <Textarea
          className="min-h-16"
          maxLength={300}
          value={skill.when}
          onChange={(event) => draft.set(`${path}/when`, event.target.value)}
        />
      </Field>
      <Field
        label="How to do it"
        hint="The steps, what to watch out for, and how to know that the work is done."
      >
        <Textarea
          className="min-h-56"
          maxLength={12000}
          value={skill.text}
          onChange={(event) => draft.set(`${path}/text`, event.target.value)}
        />
      </Field>
      <Remove
        what="this skill"
        onClick={() => {
          draft.edit({ kind: "remove", path });
          onSelect("agent");
        }}
      />
    </>
  );
}
