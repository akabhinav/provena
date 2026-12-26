"use client";

import Link from "next/link";
import { VERDICTS } from "@/features/report/facts";
import { ApprovalCard } from "@/features/approvals/approval-card";
import { Badge, Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import type { Me } from "@/lib/me";
import type { Approval } from "@/lib/types";
import { ago } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function ApprovalsPage() {
  const me = useRead<Me>("studio", "me").data;
  const waiting = useRead<Approval[]>("runtime", "approvals", { every: 5_000 });
  const decided = useRead<Approval[]>("runtime", "approvals?decided=true").data ?? [];
  return (
    <div className="mx-auto max-w-3xl p-6 lg:p-8">
      <PageHead
        title="Approvals"
        text="Agents wait here for a person. An approval counts for exactly the values that you see."
      />
      {!waiting.data && <Loading error={waiting.error} />}
      {waiting.data?.length === 0 && (
        <Empty title="Nothing waits for you">New cards appear here on their own.</Empty>
      )}
      <div className="space-y-4">
        {waiting.data?.map((approval) => (
          <ApprovalCard
            key={approval.approvalId}
            approval={approval}
            mayDecide={!!me?.roles.includes(approval.approverRole)}
          />
        ))}
      </div>
      {decided.length > 0 && (
        <section className="mt-10">
          <h2 className="mb-3 text-base font-semibold">Decided</h2>
          <Card>
            <ul className="divide-y divide-line">
              {decided.slice(0, 20).map((approval) => (
                <li key={approval.approvalId} className="flex items-center gap-3 px-4 py-2.5">
                  <Link href={`/runs/${approval.runId}`} className="min-w-0 flex-1 truncate hover:underline">
                    {approval.agentName}: <span className="font-mono text-xs">{approval.tool}</span>
                  </Link>
                  <Badge tone={["approved", "happened"].includes(approval.verdict ?? "") ? "good" : "plain"}>
                    {VERDICTS[approval.verdict ?? ""] ?? approval.verdict}
                  </Badge>
                  <span className="hidden w-24 text-right text-xs text-muted sm:block">
                    {ago(approval.createdAt)}
                  </span>
                </li>
              ))}
            </ul>
          </Card>
        </section>
      )}
    </div>
  );
}
