"use client";

import Link from "next/link";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import {
  type CaseChange,
  type Change,
  casesBetween,
  metricsBetween,
  sentenceFor,
} from "@/features/quality/compare";
import { MetricChanges } from "@/features/quality/metric-changes";
import { Field, Select } from "@/components/ui/form";
import { Badge, Card, Empty, Loading } from "@/components/ui/parts";
import type { AgentVersion } from "@/lib/types";
import type { Tone } from "@/lib/words";
import { useRead } from "@/lib/use-api";

const CHANGES: Record<Change, { text: string; tone: Tone }> = {
  WORSE: { text: "Got worse", tone: "bad" },
  FIXED: { text: "Better", tone: "good" },
  NEW: { text: "New case", tone: "accent" },
  SAME: { text: "Same", tone: "plain" },
};

export default function ComparePage() {
  const { agentId } = useParams<{ agentId: string }>();
  const chosen = useSearchParams();
  const router = useRouter();
  const read = useRead<AgentVersion[]>("studio", `agents/${agentId}/versions`);
  if (!read.data) return <Loading error={read.error} />;
  const versions = read.data.filter((version) => version.report?.isFinished);
  const after = find(versions, chosen.get("after")) ?? versions[0];
  const before = find(versions, chosen.get("before")) ?? versions[1];
  if (!after || !before) {
    return (
      <Empty title="Two tested versions are needed">
        Change the agent and test it again. Then you see here what got better and what got worse.
      </Empty>
    );
  }
  const show = (one: number, other: number) => router.replace(`?before=${one}&after=${other}`);
  return (
    <div className="space-y-6">
      <div className="grid gap-4 sm:grid-cols-2">
        <VersionChoice
          label="Before"
          versions={versions}
          value={before.bundle.version}
          onChange={(number) => show(number, after.bundle.version)}
        />
        <VersionChoice
          label="After"
          versions={versions}
          value={after.bundle.version}
          onChange={(number) => show(before.bundle.version, number)}
        />
      </div>
      <Comparison before={before} after={after} />
    </div>
  );
}

const find = (versions: AgentVersion[], number: string | null) =>
  versions.find((version) => String(version.bundle.version) === number);

function VersionChoice(props: {
  label: string;
  versions: AgentVersion[];
  value: number;
  onChange: (number: number) => void;
}) {
  return (
    <Field label={props.label}>
      <Select value={props.value} onChange={(event) => props.onChange(Number(event.target.value))}>
        {props.versions.map(({ bundle, note }) => (
          <option key={bundle.version} value={bundle.version}>
            Version {bundle.version}: {note}
          </option>
        ))}
      </Select>
    </Field>
  );
}

function Comparison({ before, after }: { before: AgentVersion; after: AgentVersion }) {
  const cases = casesBetween(before, after);
  const metrics = metricsBetween(before, after);
  return (
    <>
      <p className="text-lg font-semibold text-balance">{sentenceFor(after, cases)}</p>
      {metrics.length > 0 && <MetricChanges changes={metrics} />}
      <Card>
        <ul className="divide-y divide-line">
          {cases.map((one) => (
            <CaseRow key={one.caseId} one={one} />
          ))}
        </ul>
      </Card>
    </>
  );
}

function CaseRow({ one }: { one: CaseChange }) {
  return (
    <li className="px-4 py-3">
      <div className="flex flex-wrap items-center gap-3">
        <span className="min-w-0 flex-1 font-medium break-words">{one.title}</span>
        <span className="text-xs text-muted tabular-nums">
          {one.before ? `${one.before} runs well, now ${one.after}` : `${one.after} runs well`}
        </span>
        <Badge tone={CHANGES[one.change].tone}>{CHANGES[one.change].text}</Badge>
      </div>
      {one.change === "WORSE" &&
        one.reasons.map((reason) => (
          <p key={reason} className="text-muted">
            {reason}
          </p>
        ))}
      {one.change === "WORSE" && one.runId && (
        <Link className="text-xs text-accent underline" href={`/runs/${one.runId}`}>
          See what it did
        </Link>
      )}
    </li>
  );
}
