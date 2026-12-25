"use client";

import { useState } from "react";
import { ByHandDialog } from "@/features/value/by-hand-dialog";
import { bestFirst, hours, totalsOf } from "@/features/value/totals";
import type { AgentValue } from "@/features/value/types";
import { ValueTable } from "@/features/value/value-table";
import { Select } from "@/components/ui/form";
import { Empty, Loading, Note, PageHead } from "@/components/ui/parts";
import { Tiles } from "@/components/ui/tiles";
import type { Me } from "@/lib/me";
import { useRead } from "@/lib/use-api";

export default function ValuePage() {
  const [days, setDays] = useState(30);
  const [edited, setEdited] = useState<AgentValue>();
  const values = useRead<AgentValue[]>("runtime", `value?days=${days}`);
  const roles = useRead<Me>("studio", "me").data?.roles ?? [];
  const mayEdit = roles.includes("manager") || roles.includes("admin");
  return (
    <div className="mx-auto max-w-5xl space-y-6 p-6 lg:p-8">
      <PageHead title="Value" text="The time and money that your agents saved.">
        <Select aria-label="Time" value={days} onChange={(event) => setDays(Number(event.target.value))}>
          <option value={7}>7 days</option>
          <option value={30}>30 days</option>
          <option value={90}>90 days</option>
        </Select>
      </PageHead>
      {!values.data && <Loading error={values.error} />}
      {values.data?.length === 0 && (
        <Empty title="No real work yet">Tests and trials do not count here.</Empty>
      )}
      {!!values.data?.length && (
        <>
          <Totals values={values.data} />
          <ValueTable values={bestFirst(values.data)} onEdit={mayEdit ? setEdited : undefined} />
          <p className="max-w-prose text-xs text-muted">
            Time saved is the number of finished cases times the minutes by hand, minus the time that people
            spent on approvals. Money saved is that time at the cost of an hour, minus the cost of the models.
            A case that was not finished saves nothing.
          </p>
        </>
      )}
      {edited && <ByHandDialog value={edited} onClose={() => setEdited(undefined)} />}
    </div>
  );
}

function Totals({ values }: { values: AgentValue[] }) {
  const totals = totalsOf(values);
  const missing = values.length - totals.counted;
  return (
    <>
      <Tiles
        tiles={[
          { label: "Money saved", value: totals.saved },
          { label: "Time saved", value: totals.counted ? hours(totals.hours) : "Not known yet" },
          { label: "Finished cases", value: totals.cases.toLocaleString("en-IN") },
          { label: "Cost of models", value: totals.cost },
        ]}
      />
      {missing > 0 && (
        <Note>
          {missing === 1 ? "1 agent has" : `${missing} agents have`} no numbers yet, so the savings do not
          count {missing === 1 ? "it" : "them"}. A manager can add how long the same work takes by hand.
        </Note>
      )}
    </>
  );
}
