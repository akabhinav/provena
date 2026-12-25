"use client";

import Link from "next/link";
import { useState } from "react";
import { Days } from "@/features/report/days";
import { dayOf, useAudit, useNames } from "@/features/report/use-audit";
import { Card, Empty, Loading } from "@/components/ui/parts";

const MOST_ROWS = 200;

export function AuditLog() {
  const [days, setDays] = useState(() => ({
    from: dayOf(Date.now() - 7 * 86_400_000),
    to: dayOf(Date.now()),
  }));
  const nameOf = useNames();
  const { events: all, error } = useAudit(days.from, days.to);
  const events = all.slice(0, MOST_ROWS);
  return (
    <section>
      <div className="mb-3 flex flex-wrap items-end gap-3">
        <h2 className="mr-auto text-base font-semibold">Who did what</h2>
        <Days {...days} onChange={setDays} />
        <Link
          href="/admin/report"
          className="inline-flex h-9 items-center rounded-md border border-line bg-surface px-3.5 font-medium hover:bg-sunken"
        >
          Report for auditors
        </Link>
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
                    {nameOf(event.actor)}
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
