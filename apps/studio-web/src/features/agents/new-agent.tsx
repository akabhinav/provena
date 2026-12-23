"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { Domain, Template } from "@/lib/templates";
import type { AgentType, AgentView, Tool } from "@/lib/types";
import { DOMAIN_WORDS, TYPE_WORDS } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

type Start = { templateId: string } | { type: AgentType };
type Shown = Domain | "all" | "project" | "memory" | "nothing";

const CHOICES: { shown: Shown; title: string }[] = [
  { shown: "all", title: "All examples" },
  ...(Object.keys(DOMAIN_WORDS) as Domain[]).map((shown) => ({ shown, title: DOMAIN_WORDS[shown] })),
  { shown: "memory", title: "Memory" },
  { shown: "project", title: "Large project" },
  { shown: "nothing", title: "Start from nothing" },
];

export function NewAgent({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }) {
  const router = useRouter();
  const templates = useRead<Template[]>("studio", "templates", { when: isOpen }).data ?? [];
  const tools = useRead<Tool[]>("tools", "tools", { when: isOpen }).data;
  const [shown, setShown] = useState<Shown>("all");
  const [name, setName] = useState("");
  const [start, setStart] = useState<Start>();
  const create = useChange(() => api.post<AgentView>("studio", "agents", { name: name.trim(), ...start }), {
    refresh: ["studio"],
    then: (view) => router.push(`/agents/${view.agentId}`),
  });
  return (
    <Dialog title="New agent" isOpen={isOpen} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          create.mutate(undefined);
        }}
      >
        <Field label="Name">
          <Input
            autoFocus
            required
            maxLength={80}
            value={name}
            placeholder="Invoice checker"
            onChange={(event) => setName(event.target.value)}
          />
        </Field>
        <div role="group" aria-label="What the agent is for" className="flex flex-wrap gap-1.5">
          {CHOICES.map((choice) => (
            <button
              key={choice.shown}
              type="button"
              aria-pressed={shown === choice.shown}
              onClick={() => setShown(choice.shown)}
              className={cn(
                "cursor-pointer rounded-full border border-line px-3 py-1 text-xs font-medium text-muted hover:text-ink",
                shown === choice.shown && "border-accent bg-accent-soft text-ink",
              )}
            >
              {choice.title}
            </button>
          ))}
        </div>
        <fieldset>
          <legend className="sr-only">Start from</legend>
          {/* A fixed height, so that the dialog does not jump from one part of the company to the next. */}
          <div className="grid h-80 auto-rows-min gap-2 overflow-y-auto p-0.5 sm:grid-cols-2">
            {shown === "nothing"
              ? (Object.keys(TYPE_WORDS) as AgentType[]).map((type) => (
                  <Choice
                    key={type}
                    {...TYPE_WORDS[type]}
                    value={{ type }}
                    chosen={start}
                    onChoose={setStart}
                  />
                ))
              : templates
                  .filter((item) => isShown(item, shown))
                  .map((item) => (
                    <Choice
                      key={item.id}
                      title={item.title}
                      text={item.summary}
                      note={noteFor(item, tools)}
                      value={{ templateId: item.id }}
                      chosen={start}
                      onChoose={setStart}
                    />
                  ))}
          </div>
        </fieldset>
        <div className="flex justify-end gap-2">
          <Button onClick={onClose}>Cancel</Button>
          <Button look="main" type="submit" isBusy={create.isPending} disabled={!name.trim() || !start}>
            Create
          </Button>
        </div>
      </form>
    </Dialog>
  );
}

/** The many small agents of a large project would hide all other examples, so only its lead stands there. */
function isShown({ domain, project, spec }: Template, shown: Shown): boolean {
  if (shown === "project") return !!project;
  if (shown === "memory") return !!spec.memory;
  return (!project || !!spec.team) && (shown === "all" || domain === shown);
}

/** Says before the start what is still missing, so that nobody is surprised in the builder. */
function noteFor({ domain, spec }: Template, tools?: Tool[]): string {
  const missing = (spec.tools ?? []).filter((grant) => !tools?.some((tool) => tool.name === grant.name));
  const kind = `${DOMAIN_WORDS[domain]}, ${TYPE_WORDS[spec.type].title.toLowerCase()}`;
  return tools && missing.length > 0 ? `${kind}. ${missing.length} tools to connect first` : kind;
}

interface ChoiceProps {
  title: string;
  text: string;
  note?: string;
  value: Start;
  chosen?: Start;
  onChoose: (start: Start) => void;
}

function Choice({ title, text, note, value, chosen, onChoose }: ChoiceProps) {
  const isChosen = JSON.stringify(chosen) === JSON.stringify(value);
  return (
    <label
      className={cn(
        "cursor-pointer rounded-md border border-line px-3 py-2 has-focus-visible:outline-2",
        isChosen && "border-accent bg-accent-soft",
      )}
    >
      <input
        type="radio"
        name="start"
        className="sr-only"
        checked={isChosen}
        onChange={() => onChoose(value)}
      />
      <span className="block font-medium">{title}</span>
      <span className="block text-xs text-muted">{text}</span>
      {note && <span className="mt-1 block text-xs font-medium">{note}</span>}
    </label>
  );
}
