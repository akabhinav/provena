import type { ReactNode } from "react";
import Link from "next/link";
import { hours } from "./totals";
import type { AgentValue } from "./types";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/parts";
import { money } from "@/lib/words";

interface Props {
  values: AgentValue[];
  /** Missing for people who may look but not change the numbers. */
  onEdit?: (value: AgentValue) => void;
}

export function ValueTable({ values, onEdit }: Props) {
  return (
    <Card className="relative overflow-x-auto">
      <table className="w-full text-left">
        <thead className="text-xs text-muted">
          <tr>
            {["Agent", "Cases", "Approvals", "By hand", "Models", "Time saved", "Money saved"].map(
              (title, index) => (
                <th key={title} className={`px-4 py-2 font-medium ${index ? "text-right" : ""}`}>
                  {title}
                </th>
              ),
            )}
            <th>
              <span className="sr-only">Change</span>
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-line border-t border-line tabular-nums">
          {values.map((value) => (
            <Row key={value.work.agentId + value.work.currency} value={value} onEdit={onEdit} />
          ))}
        </tbody>
      </table>
    </Card>
  );
}

function Row({ value, onEdit }: { value: AgentValue; onEdit?: (value: AgentValue) => void }) {
  const { work, byHand, saved } = value;
  return (
    <tr>
      <td className="px-4 py-2.5">
        <Link className="font-medium hover:underline" href={`/agents/${work.agentId}`}>
          {work.agentName}
        </Link>
        {work.failed > 0 && <span className="block text-xs text-muted">{work.failed} not finished</span>}
      </td>
      <Cell>{work.cases}</Cell>
      <Cell>{work.approvals}</Cell>
      <Cell>{byHand ? `${byHand.minutesPerCase} min` : "?"}</Cell>
      <Cell>{money(work.modelCost, work.currency)}</Cell>
      <Cell>{saved ? hours(saved.hours) : "?"}</Cell>
      <Cell>
        <span className="font-medium">{saved ? money(saved.money, work.currency) : "?"}</span>
      </Cell>
      <td className="px-4 py-2.5 text-right">
        {onEdit && (
          <Button small aria-label={`Numbers for ${work.agentName}`} onClick={() => onEdit(value)}>
            {byHand ? "Change" : "Add numbers"}
          </Button>
        )}
      </td>
    </tr>
  );
}

function Cell({ children }: { children: ReactNode }) {
  return <td className="px-4 py-2.5 text-right whitespace-nowrap">{children}</td>;
}
