"use client";

import Link from "next/link";
import { useNames } from "@/features/report/use-audit";
import { Badge, Card, Empty, Loading } from "@/components/ui/parts";
import { ago } from "@/lib/words";
import { useRead } from "@/lib/use-api";

interface Erasure {
  erasureId: string;
  userId: string;
  requestedBy: string;
  requestedAt: string;
  runs: number;
  finishedAt: string | null;
}

/** The proof that a person was forgotten. It has no name, because the name is gone too. */
export function Erasures() {
  const { data, error } = useRead<Erasure[]>("runtime", "privacy/erasures", { every: 5_000 });
  const nameOf = useNames();
  return (
    <section>
      <h2 className="mb-1 text-base font-semibold">Erased people</h2>
      <p className="mb-3 max-w-prose text-muted">
        When somebody asks to be forgotten, open them on the{" "}
        <Link className="underline" href="/admin/people">
          People page
        </Link>{" "}
        and erase their data. This list is your proof.
      </p>
      {!data && <Loading error={error} />}
      {data?.length === 0 && <Empty title="Nobody was erased yet" />}
      {!!data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {data.map((erasure) => (
              <li key={erasure.erasureId} className="flex flex-wrap items-center gap-3 px-4 py-2.5">
                <div className="min-w-0 flex-1">
                  <p className="truncate font-mono text-xs">{erasure.userId}</p>
                  <p className="text-xs text-muted">
                    Asked by {nameOf(erasure.requestedBy)}, {ago(erasure.requestedAt)}. {erasure.runs}{" "}
                    {erasure.runs === 1 ? "run" : "runs"} deleted.
                  </p>
                </div>
                <Badge tone={erasure.finishedAt ? "good" : "warn"}>
                  {erasure.finishedAt ? "Done" : "At work"}
                </Badge>
              </li>
            ))}
          </ul>
        </Card>
      )}
    </section>
  );
}
