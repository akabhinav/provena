"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { AgentType, AgentView, Template } from "@/lib/types";
import { TYPE_WORDS } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

type Start = { templateId: string } | { type: AgentType };

export function NewAgent({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }) {
  const router = useRouter();
  const templates = useRead<Template[]>("studio", "templates", { when: isOpen }).data ?? [];
  const [name, setName] = useState("");
  const [start, setStart] = useState<Start>({ type: "task" });
  const create = useChange(() => api.post<AgentView>("studio", "agents", { name: name.trim(), ...start }), {
    refresh: ["studio"],
    then: (view) => router.push(`/agents/${view.agentId}`),
  });
  const choices: { start: Start; title: string; text: string; group: string }[] = [
    ...templates.map((item) => ({
      start: { templateId: item.id },
      title: item.title,
      text: item.summary,
      group: "From an example",
    })),
    ...(Object.keys(TYPE_WORDS) as AgentType[]).map((type) => ({
      start: { type },
      ...TYPE_WORDS[type],
      group: "From nothing",
    })),
  ];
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
        {["From an example", "From nothing"].map((group) => (
          <fieldset key={group}>
            <legend className="mb-2 text-xs font-medium text-muted">{group}</legend>
            <div className="grid gap-2 sm:grid-cols-2">
              {choices
                .filter((choice) => choice.group === group)
                .map((choice) => {
                  const isChosen = JSON.stringify(choice.start) === JSON.stringify(start);
                  return (
                    <label
                      key={choice.title}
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
                        onChange={() => setStart(choice.start)}
                      />
                      <span className="block font-medium">{choice.title}</span>
                      <span className="block text-xs text-muted">{choice.text}</span>
                    </label>
                  );
                })}
            </div>
          </fieldset>
        ))}
        <div className="flex justify-end gap-2">
          <Button onClick={onClose}>Cancel</Button>
          <Button look="main" type="submit" isBusy={create.isPending} disabled={!name.trim()}>
            Create
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
