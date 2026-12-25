"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { CaseCard } from "@/features/trials/case-card";
import { isSettled, numbersOf } from "@/features/trials/numbers";
import type { TrialCase, TrialView } from "@/features/trials/types";
import { Checkbox } from "@/components/ui/form";
import { Loading, PageHead } from "@/components/ui/parts";
import { Tiles } from "@/components/ui/tiles";
import { money } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export default function TrialPage() {
  const { agentId, trialId } = useParams<{ agentId: string; trialId: string }>();
  const [onlyDifferent, setOnlyDifferent] = useState(false);
  const { data, error } = useRead<TrialView>("runtime", `trials/${trialId}`, {
    every: 2_000,
    until: (view) => view.cases.every((one) => isSettled(one)),
  });
  if (!data) {
    return (
      <div className="p-8">
        <Loading error={error} />
      </div>
    );
  }
  const shown = data.cases.filter((one) => !onlyDifferent || one.verdict !== "SAME");
  return (
    <div className="mx-auto max-w-4xl space-y-6 p-6 lg:p-8">
      <Link className="text-sm text-muted underline" href={`/agents/${agentId}/trials`}>
        All trials
      </Link>
      <PageHead
        title={data.trial.name}
        text={`Version ${data.trial.version}. The agent changed nothing in your apps.`}
      />
      <Result cases={data.cases} />
      <Checkbox
        label="Hide the cases with the same decision"
        checked={onlyDifferent}
        onChange={(event) => setOnlyDifferent(event.target.checked)}
      />
      {shown.map((one) => (
        <CaseCard key={one.run.runId} one={one} />
      ))}
      {shown.length === 0 && <p className="text-muted">Every case had the same decision.</p>}
    </div>
  );
}

function Result({ cases }: { cases: TrialCase[] }) {
  const numbers = numbersOf(cases);
  const share = (part: number, all: number) => (all ? `${part} of ${all}` : "No data yet");
  return (
    <Tiles
      tiles={[
        { label: "Same decision as people", value: share(numbers.same, numbers.compared) },
        { label: "Agent right, people wrong", value: String(numbers.agentBetter) },
        { label: "Done without asking a person", value: share(numbers.alone, numbers.over) },
        {
          label: `Model cost, ${numbers.seconds.toFixed(0)} s for each case`,
          value: money(numbers.cost, cases[0]?.run.currency ?? "INR"),
        },
      ]}
    />
  );
}
