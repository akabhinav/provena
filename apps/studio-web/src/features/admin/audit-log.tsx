"use client";

import { useState } from "react";
import { useQueries } from "@tanstack/react-query";
import { Field, Input } from "@/components/ui/form";
import { Card, Empty, Loading } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useRead } from "@/lib/use-api";

interface AuditEvent {
  happenedAt: string;
  actor: string;
  action: string;
  subject: string;
  details: Record<string, unknown>;
}

const SERVICES = ["studio", "runtime", "tools", "models", "knowledge"] as const;
const MOST_ROWS = 200;
const dayOf = (time: number) => new Date(time).toISOString().slice(0, 10);

/** Each service keeps its own part of the log. Here they are one list, newest first. */
export function AuditLog() {
  const [from, setFrom] = useState(() => dayOf(Date.now() - 7 * 86_400_000));
  const [to, setTo] = useState(() => dayOf(Date.now()));
  const people = useRead<{ userId: string; name: string }[]>("studio", "people").data ?? [];
  const nameOf = new Map(people.map((person) => [person.userId, person.name]));
  const parts = useQueries({
    queries: SERVICES.map((service) => ({
      queryKey: [service, "audit", from, to],
      queryFn: () => api.get<AuditEvent[]>(service, `audit?from=${from}&to=${to}`),
    })),
  });
  const events = parts
    .flatMap((part) => part.data ?? [])
    .sort((one, other) => other.happenedAt.localeCompare(one.happenedAt))
    .slice(0, MOST_ROWS);
  const error = parts.find((part) => part.error)?.error;
  return (
    <section>
      <div className="mb-3 flex flex-wrap items-end gap-3">
        <h2 className="mr-auto text-base font-semibold">Who did what</h2>
        <Field label="From">
          <Input
            type="date"
            value={from}
            max={to}
            onChange={(event) => event.target.value && setFrom(event.target.value)}
          />
        </Field>
        <Field label="To">
          <Input
            type="date"
            value={to}
            min={from}
            onChange={(event) => event.target.value && setTo(event.target.value)}
          />
        </Field>
      </div>
      {error && <Loading error={error} />}
      {events.length === 0 && !error && <Empty title="Nothing happened on these days" />}
      {events.length > 0 && (
        <Card className="max-h-[32rem] overflow-auto">
          <table className="w-full text-left">
            <thead className="sticky top-0 bg-surface text-xs text-muted">
              <tr>
                {["Time", "Who", "What", "Details"].map((title) => (
                  <th key={title} className="px-4 py-2 font-medium">
                    {title}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {events.map((event, index) => (
                <tr key={index} className="align-top">
                  <td className="px-4 py-2 whitespace-nowrap tabular-nums">
                    {new Date(event.happenedAt).toLocaleString("en-GB")}
                  </td>
                  <td className="max-w-40 truncate px-4 py-2" title={event.actor}>
                    {nameOf.get(event.actor) ?? event.actor}
                  </td>
                  <td className="px-4 py-2 font-mono text-xs leading-5">{event.action}</td>
                  <td className="px-4 py-2 text-xs break-all text-muted">{JSON.stringify(event.details)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
    </section>
  );
}
