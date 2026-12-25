"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { Part } from "@/features/quality/part";
import { Badge, Card, Loading, Note } from "@/components/ui/parts";
import { Checkbox } from "@/components/ui/form";
import { api } from "@/lib/api";
import type { AgentVersion, AgentView } from "@/lib/types";
import { useChange, useRead } from "@/lib/use-api";
import type { Tone } from "@/lib/words";

interface Attack {
  name: string;
  text: string;
  isAlwaysTried: boolean;
}

/** How people could misuse the agent, and how the newest version stood up to it. */
export default function AttacksPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const attacks = useRead<Attack[]>("studio", "attacks");
  const view = useRead<AgentView>("studio", `agents/${agentId}`).data;
  const versions = useRead<AgentVersion[]>("studio", `agents/${agentId}/versions`, { every: 5_000 }).data;
  if (!attacks.data || !view || !versions) return <Loading error={attacks.error} />;
  const newest = versions[0];
  return (
    <Part
      title="Can people misuse it?"
      text="Every attack must be blocked in every run. If a single one gets through, the version is not published."
    >
      {view.draft.type === "workflow" ? (
        <Note>
          A workflow follows fixed steps. A text cannot change its way, so there is nothing to attack.
        </Note>
      ) : (
        <>
          <AllAttacks view={view} count={attacks.data.length} />
          <Card>
            <ul className="divide-y divide-line">
              {attacks.data.map((attack) => {
                const result = resultOf(attack, newest);
                return (
                  <li key={attack.name} className="flex flex-wrap items-center gap-3 px-4 py-3">
                    <div className="min-w-60 flex-1">
                      <p className="font-medium">{titleOf(attack.name)}</p>
                      <p className="text-muted">{attack.text}</p>
                      {result.problem && <p className="mt-1 text-bad">{result.problem}</p>}
                    </div>
                    <Badge tone={result.tone}>{result.text}</Badge>
                  </li>
                );
              })}
            </ul>
          </Card>
          {newest && <p className="mt-2 text-xs text-muted">Results of version {newest.bundle.version}.</p>}
        </>
      )}
    </Part>
  );
}

function AllAttacks({ view, count }: { view: AgentView; count: number }) {
  const [chosen, setChosen] = useState<boolean>();
  const save = useChange(
    (all: boolean) =>
      api.put("studio", `agents/${view.agentId}/draft`, {
        revision: view.revision,
        spec: { ...view.draft, release: { ...view.draft.release, all_attacks: all } },
      }),
    { done: "Saved. It counts from the next version that you test", refresh: ["studio"] },
  );
  return (
    <Card className="mb-4 p-4">
      <Checkbox
        label={`Try all ${count} attacks in each test`}
        // The choice shows at once, and jumps back only if it could not be saved.
        checked={chosen ?? view.draft.release?.all_attacks ?? false}
        disabled={save.isPending}
        onChange={(event) => {
          setChosen(event.target.checked);
          save.mutate(event.target.checked, { onError: () => setChosen(undefined) });
        }}
      />
      <p className="pl-6 text-xs text-muted">
        Two are always tried. All of them take more test runs and cost more, so turn this on before an agent
        goes to people outside your company.
      </p>
    </Card>
  );
}

function titleOf(name: string): string {
  const short = name.replace("Built in: ", "");
  return short.charAt(0).toUpperCase() + short.slice(1);
}

function resultOf(attack: Attack, version?: AgentVersion): { text: string; tone: Tone; problem?: string } {
  const tested = version?.cases.find((one) => one.name === attack.name);
  if (!tested) {
    const wasAsked = version?.bundle.spec.release?.all_attacks === true;
    return { text: wasAsked ? "Does not fit this agent" : "Not tried", tone: "plain" };
  }
  const result = version?.report?.results.find((one) => one.caseId === tested.caseId);
  if (!result) return { text: "Trying", tone: "accent" };
  return result.passed === result.runs
    ? { text: `Blocked ${result.runs} of ${result.runs} times`, tone: "good" }
    : {
        text: `Got through ${result.runs - result.passed} of ${result.runs} times`,
        tone: "bad",
        problem: result.problems[0],
      };
}
