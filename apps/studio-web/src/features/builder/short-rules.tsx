"use client";

import { useState } from "react";
import { Plus, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";

const MOST = 10;

interface Props {
  title: string;
  placeholder: string;
  rules: string[];
  onChange: (rules: string[]) => void;
}

/** A few short rules, each one complete. They win over the instructions of the agent. */
export function ShortRules({ title, placeholder, rules, onChange }: Props) {
  const [text, setText] = useState("");
  const isReady = text.trim().length >= 3 && rules.length < MOST;
  const add = () => {
    if (!isReady) return;
    onChange([...rules, text.trim()]);
    setText("");
  };
  return (
    <div>
      <p className="mb-1 text-xs font-medium text-muted">{title}</p>
      <ul className="space-y-1">
        {rules.map((rule, index) => (
          <li key={rule} className="flex items-start gap-2 rounded-md bg-sunken px-3 py-1.5 text-sm">
            <span className="min-w-0 flex-1 break-words">{rule}</span>
            <button
              type="button"
              aria-label={`Remove: ${rule}`}
              className="mt-0.5 cursor-pointer text-muted hover:text-ink"
              onClick={() => onChange(rules.filter((_, other) => other !== index))}
            >
              <X className="size-3.5" />
            </button>
          </li>
        ))}
      </ul>
      {rules.length < MOST && (
        <div className="mt-1 flex gap-2">
          <Input
            aria-label={title}
            maxLength={300}
            placeholder={placeholder}
            value={text}
            onChange={(event) => setText(event.target.value)}
            onKeyDown={(event) => event.key === "Enter" && add()}
            onBlur={add}
          />
          <Button aria-label={`Add to: ${title}`} disabled={!isReady} onClick={add}>
            <Plus className="size-4" aria-hidden />
          </Button>
        </div>
      )}
    </div>
  );
}
