import { Check, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { SpecChange } from "@/lib/types";

/** The old value is kept here, because it is gone from the draft once the person accepts. */
export type ShownChange = SpecChange & { before: unknown };

interface Props {
  changes: ShownChange[];
  answer?: "accepted" | "refused";
  onDecide: (answer: "accepted" | "refused") => void;
}

/** Edits as a person reads them: where, what was there, and what comes instead. */
export function Proposal({ changes, answer, onDecide }: Props) {
  return (
    <div className="mt-2 rounded-md border border-line">
      <ul className="divide-y divide-line font-mono text-xs">
        {changes.map((change, index) => (
          <li key={index} className="space-y-1 p-2">
            <span className="block text-muted">{placeOf(change.path)}</span>
            {change.kind !== "add" && (
              <span className="block break-words whitespace-pre-wrap text-bad line-through">
                {show(change.before)}
              </span>
            )}
            {change.kind !== "remove" && (
              <span className="block break-words whitespace-pre-wrap text-good">{show(change.value)}</span>
            )}
          </li>
        ))}
      </ul>
      <div className="flex gap-2 border-t border-line p-2">
        {answer ? (
          <span className="text-xs text-muted">
            {answer === "accepted" ? "You accepted this" : "You refused this"}
          </span>
        ) : (
          <>
            <Button small look="main" onClick={() => onDecide("accepted")}>
              <Check className="size-3.5" aria-hidden /> Accept
            </Button>
            <Button small onClick={() => onDecide("refused")}>
              <X className="size-3.5" aria-hidden /> Refuse
            </Button>
          </>
        )}
      </div>
    </div>
  );
}

const PLACES: Record<string, string> = {
  name: "Name",
  role: "Instructions",
  model: "Model",
  knowledge: "Knowledge",
  tools: "Tool",
  guardrails: "Checks",
  limits: "Limits",
  release: "Tests",
  rollout: "Start",
  team: "Team",
  steps: "Step",
  skills: "Skill",
  watch: "Schedule",
  memory: "Memory",
  sandbox: "Sandbox",
};

/** "/tools/2/approver" becomes "Tool 3, approver". */
export function placeOf(path: string): string {
  const [, group = "", ...rest] = path.split("/");
  const [first = "", ...others] = rest;
  const isInList = /^\d+$/.test(first);
  const place = `${PLACES[group] ?? group}${isInList ? ` ${Number(first) + 1}` : ""}`;
  return [place, ...(isInList ? others : rest)].join(", ").replaceAll("_", " ");
}

export function withBefore(spec: unknown, changes: SpecChange[]): ShownChange[] {
  return changes.map((change) => ({ ...change, before: valueAt(spec, change.path) }));
}

function valueAt(spec: unknown, path: string): unknown {
  return path
    .slice(1)
    .split("/")
    .reduce((box, key) => (box as Record<string, unknown> | undefined)?.[key], spec);
}

function show(value: unknown): string {
  if (value === undefined) return "nothing";
  return typeof value === "string" ? value : JSON.stringify(value);
}
