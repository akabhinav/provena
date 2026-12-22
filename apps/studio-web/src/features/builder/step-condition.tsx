"use client";

import { Plus, X } from "lucide-react";
import { readValue } from "./steps";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import type { Compare, Comparison, Condition } from "@/lib/types";

const WORDS: Record<Comparison, string> = {
  equal: "is equal to",
  not_equal: "is different from",
  more_than: "is more than",
  less_than: "is less than",
  contains: "contains",
  is_empty: "is empty",
  is_not_empty: "is not empty",
};
const NEEDS_NO_SECOND: Comparison[] = ["is_empty", "is_not_empty"];
const EMPTY: Compare = { left: "", is: "equal", right: "" };

type Join = "all" | "any";

/** One comparison, or several of which all or any must be true. */
export function ConditionFields({
  when,
  onChange,
}: {
  when?: Condition;
  onChange: (when: Condition) => void;
}) {
  const { join, parts } = read(when);
  const save = (next: Compare[], how: Join = join) =>
    onChange(next.length === 1 ? (next[0] ?? EMPTY) : how === "all" ? { all: next } : { any: next });
  return (
    <div className="space-y-3">
      {parts.map((part, at) => (
        <div key={at} className="space-y-2">
          {at > 0 && (
            <div className="flex items-center gap-1.5">
              <Select
                aria-label="How the comparisons belong together"
                className="flex-1"
                value={join}
                onChange={(event) => save(parts, event.target.value as Join)}
              >
                <option value="all">and</option>
                <option value="any">or</option>
              </Select>
              <Button
                look="quiet"
                aria-label="Remove this comparison"
                onClick={() => save(parts.filter((_, other) => other !== at))}
              >
                <X className="size-4" aria-hidden />
              </Button>
            </div>
          )}
          <CompareFields
            part={part}
            onChange={(next) => save(parts.map((old, other) => (other === at ? next : old)))}
          />
        </div>
      ))}
      <Button small disabled={parts.length >= 10} onClick={() => save([...parts, EMPTY])}>
        <Plus className="size-3.5" aria-hidden /> Add a comparison
      </Button>
    </div>
  );
}

function CompareFields({ part, onChange }: { part: Compare; onChange: (part: Compare) => void }) {
  const isSingle = NEEDS_NO_SECOND.includes(part.is);
  const choose = (is: Comparison) =>
    onChange(
      NEEDS_NO_SECOND.includes(is) ? { left: part.left, is } : { ...part, is, right: part.right ?? "" },
    );
  return (
    <>
      <Field label="This value">
        <Input
          className="font-mono text-xs"
          value={String(part.left)}
          onChange={(event) => onChange({ ...part, left: event.target.value })}
        />
      </Field>
      <Select
        aria-label="Comparison"
        value={part.is}
        onChange={(event) => choose(event.target.value as Comparison)}
      >
        {Object.entries(WORDS).map(([is, words]) => (
          <option key={is} value={is}>
            {words}
          </option>
        ))}
      </Select>
      {!isSingle && (
        <Input
          aria-label="Other value"
          className="font-mono text-xs"
          value={String(part.right ?? "")}
          onChange={(event) => onChange({ ...part, right: readValue(event.target.value, "boolean") })}
        />
      )}
    </>
  );
}

function read(when?: Condition): { join: Join; parts: Compare[] } {
  if (!when) return { join: "all", parts: [EMPTY] };
  if ("all" in when) return { join: "all", parts: when.all };
  return "any" in when ? { join: "any", parts: when.any } : { join: "all", parts: [when] };
}
