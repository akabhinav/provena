"use client";

import Link from "next/link";
import { useState } from "react";
import { Download, Printer } from "lucide-react";
import { Days } from "@/features/report/days";
import { FactTable } from "@/features/report/fact-table";
import { actionsIn, changesIn, type DecidedApproval } from "@/features/report/facts";
import { actionRows, agentRows, decisionRows, eventRows } from "@/features/report/rows";
import { dayOf, MOST_EVENTS, useAudit, useNames } from "@/features/report/use-audit";
import { Button } from "@/components/ui/button";
import { Loading, Note, PageHead } from "@/components/ui/parts";
import { Tiles } from "@/components/ui/tiles";
import { saveCsv } from "@/lib/csv";
import type { Me } from "@/lib/me";
import type { AgentSummary } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function ReportPage() {
  const [days, setDays] = useState(() => ({
    from: dayOf(Date.now() - 30 * 86_400_000),
    to: dayOf(Date.now()),
  }));
  const [today] = useState(() => dayOf(Date.now()));
  const me = useRead<Me>("studio", "me").data;
  return (
    <div className="mx-auto max-w-5xl space-y-8 p-6 lg:p-8 print:max-w-none print:p-0">
      <Link className="text-sm text-muted underline print:hidden" href="/admin">
        Company
      </Link>
      <PageHead
        title="Audit report"
        text={`${me?.company ?? ""}, ${days.from} to ${days.to}. Made by ${me?.name ?? ""} on ${today}. All times are UTC.`}
      />
      <div className="flex flex-wrap items-end gap-3 print:hidden">
        <Days {...days} onChange={setDays} />
      </div>
      <Report {...days} />
    </div>
  );
}

function Report({ from, to }: { from: string; to: string }) {
  const audit = useAudit(from, to);
  const nameOf = useNames();
  const decided = useRead<DecidedApproval[]>("runtime", `approvals/decided?from=${from}&to=${to}`);
  const agents = useRead<AgentSummary[]>("studio", "agents");
  const error = audit.error ?? decided.error ?? agents.error;
  if (error || !audit.isReady || !decided.data || !agents.data) return <Loading error={error} />;

  const agentNames = new Map(agents.data.map((agent) => [agent.agentId, agent.name]));
  const actions = actionsIn(audit.events);
  const parts = {
    agents: agentRows(agents.data),
    decisions: decisionRows(decided.data, nameOf),
    actions: actionRows(actions, (agentId) => agentNames.get(agentId) ?? agentId),
    changes: eventRows(changesIn(audit.events), nameOf),
  };
  const save = (name: string, rows: string[][]) => saveCsv(`provena-${name}-${from}-to-${to}.csv`, rows);
  const refused = decided.data.filter((one) => one.approval.verdict === "rejected").length;
  const alone = actions.filter((action) => !action.byPerson).length;
  return (
    <>
      <div className="flex flex-wrap gap-2 print:hidden">
        <Button look="main" onClick={() => window.print()}>
          <Printer className="size-4" aria-hidden /> Print or save as PDF
        </Button>
        <SaveButton title="Decisions" onClick={() => save("decisions", parts.decisions)} />
        <SaveButton title="Actions" onClick={() => save("actions", parts.actions)} />
        <SaveButton title="Whole log" onClick={() => save("log", eventRows(audit.events, nameOf))} />
      </div>
      {(audit.isCut || decided.data.length >= MOST_EVENTS) && (
        <Note tone="warn">
          There is more on these days than one report can hold, and the oldest rows are missing. Choose fewer
          days.
        </Note>
      )}
      <Tiles
        tiles={[
          { label: "Live agents today", value: String(parts.agents.length - 1) },
          { label: "Actions in your apps", value: actions.length.toLocaleString("en-IN") },
          { label: "Of these without a person", value: alone.toLocaleString("en-IN") },
          { label: "Requests that people refused", value: `${refused} of ${decided.data.length}` },
        ]}
      />
      <FactTable
        title="Live agents"
        text="The agents that are live today, and how much they may do alone."
        rows={parts.agents}
      />
      <FactTable
        title="Decisions of people"
        text="Every time an agent had to ask, what it wanted, and who decided."
        rows={parts.decisions}
      />
      <FactTable
        title="Actions in your apps"
        text="Everything that agents changed or tried to change. Reading is not listed."
        rows={parts.actions}
      />
      <FactTable
        title="Changes by people"
        text="New versions, releases, connections, limits and other settings."
        rows={parts.changes}
      />
    </>
  );
}

function SaveButton({ title, onClick }: { title: string; onClick: () => void }) {
  return (
    <Button onClick={onClick}>
      <Download className="size-4" aria-hidden /> {title} (CSV)
    </Button>
  );
}
