"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { CHOICES, isShown, noteFor, type Shown } from "./examples";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { Template } from "@/lib/templates";
import type { AgentType, AgentView, Tool } from "@/lib/types";
import { TYPE_WORDS } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

type Start = { templateId: string } | { type: AgentType };
export function NewAgent({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }) {
  const router = useRouter();
  const templates = useRead<Template[]>("studio", "templates", { when: isOpen }).data ?? [];
  const tools = useRead<Tool[]>("tools", "tools", { when: isOpen }).data;
  const [shown, setShown] = useState<Shown>("all");
  const [words, setWords] = useState("");
  const [name, setName] = useState("");
  const [start, setStart] = useState<Start>();
  const create = useChange(() => api.post<AgentView>("studio", "agents", { name: name.trim(), ...start }), {
    refresh: ["studio"],
    then: (view) => router.push(`/agents/${view.agentId}`),
  });
  const found = templates.filter((item) => isShown(item, shown, words));
  const choose = (item: Template) => {
    if (!name || templates.some(({ title }) => title === name)) setName(item.title);
    setStart({ templateId: item.id });
  };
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
        {shown !== "nothing" && (
          <Input
            type="search"
            aria-label="Search the examples"
            placeholder="Search, for example interview or invoice"
            value={words}
            onChange={(event) => setWords(event.target.value)}
          />
        )}
        <fieldset>
          <legend className="sr-only">Start from</legend>
          {/* A fixed height, so that the dialog does not jump from one part of the company to the next. */}
          <div className="grid h-64 auto-rows-min gap-2 overflow-y-auto p-0.5 sm:grid-cols-2">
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
              : found.map((item) => (
                  <Choice
                    key={item.id}
                    title={item.title}
                    text={item.summary}
                    note={noteFor(item, tools)}
                    value={{ templateId: item.id }}
                    chosen={start}
                    onChoose={() => choose(item)}
                  />
                ))}
            {shown !== "nothing" && found.length === 0 && (
              <p className="p-2 text-muted">No example fits. Describe your agent instead, and get a plan.</p>
            )}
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
