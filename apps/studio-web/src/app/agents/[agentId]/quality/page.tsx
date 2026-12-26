"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import type { ReactNode } from "react";
import { FixList } from "@/features/quality/fix-list";
import { Part } from "@/features/quality/part";
import { QualityAlerts } from "@/features/quality/quality-alerts";
import { ScoreRow } from "@/features/quality/score-row";
import { metricsOf, reportOf, toFix } from "@/features/quality/summary";
import { SuggestFix } from "@/features/quality/suggest-fix";
import { Verdict } from "@/features/quality/verdict";
import { VersionBars } from "@/features/quality/version-bars";
import { TestDraft } from "@/features/releases/test-draft";
import { Card, Empty, Loading } from "@/components/ui/parts";
import type { AgentVersion, AgentView } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function QualityPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const view = useRead<AgentView>("studio", `agents/${agentId}`).data;
  const versions = useRead<AgentVersion[]>("studio", `agents/${agentId}/versions`, { every: 2_000 });
  if (!view || !versions.data) return <Loading error={versions.error} />;
  const newest = versions.data[0];
  return (
    <div className="space-y-8">
      <QualityAlerts agentId={agentId} />
      {newest ? (
        <Answers view={view} newest={newest} versions={versions.data} />
      ) : (
        <Empty title="Not tested yet">
          Add a few <CasesLink agentId={agentId}>test cases</CasesLink>, then test the draft. You will see
          here how good this agent is, what goes wrong, and what to fix next.
        </Empty>
      )}
      <Part title="Test again" text="Changed something? Test the draft. It becomes a new version.">
        <TestDraft view={view} />
      </Part>
    </div>
  );
}

interface AnswersProps {
  view: AgentView;
  newest: AgentVersion;
  versions: AgentVersion[];
}

/** How good is it, what goes wrong, and is it getting better. In this order. */
function Answers({ view, newest, versions }: AnswersProps) {
  const metrics = metricsOf(newest);
  const fixes = toFix(newest);
  return (
    <>
      <Verdict version={newest} isLive={view.deployment?.liveVersion === newest.bundle.version} />
      {fixes.length > 0 && (
        <Part
          title="What to fix next"
          text="The most important first."
          action={<SuggestFix view={view} wentWrong={fixes.map(reportOf)} />}
        >
          <FixList agentId={view.agentId} items={fixes} />
        </Part>
      )}
      {metrics.length > 0 && (
        <Part
          title="How good is it?"
          text="An AI judge measures every test run. The weakest point comes first, with an example."
        >
          <Card className="px-4 py-1">
            <ul className="divide-y divide-line">
              {metrics.map((metric) => (
                <ScoreRow key={metric.metric} score={metric} note={metric.worstCase} />
              ))}
            </ul>
          </Card>
        </Part>
      )}
      {versions.filter((version) => version.score !== null).length > 1 && (
        <Part title="Is it getting better?" text="Test runs that went well. Open a version to compare it.">
          <Card className="p-4">
            <VersionBars agentId={view.agentId} versions={versions} />
          </Card>
        </Part>
      )}
    </>
  );
}

function CasesLink({ agentId, children }: { agentId: string; children: ReactNode }) {
  return (
    <Link className="text-accent underline" href={`/agents/${agentId}/quality/cases`}>
      {children}
    </Link>
  );
}
