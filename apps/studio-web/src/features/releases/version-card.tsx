"use client";

import Link from "next/link";
import { useState } from "react";
import { ChevronRight, LoaderCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge, Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { AgentVersion, Deployment } from "@/lib/types";
import { ago, type Tone } from "@/lib/words";
import { useChange } from "@/lib/use-api";

const STATES: Record<AgentVersion["status"], { text: string; tone: Tone }> = {
  TESTING: { text: "Tests are running", tone: "accent" },
  PASSED: { text: "Passed", tone: "good" },
  FAILED: { text: "Did not pass", tone: "bad" },
  PUBLISHED: { text: "Published", tone: "plain" },
};

/** One frozen version: what changed, how it did in its tests, and the way to make it live. */
export function VersionCard({
  version,
  deployment,
}: {
  version: AgentVersion;
  deployment: Deployment | null;
}) {
  const { bundle, status } = version;
  const [isOpen, setOpen] = useState(status === "FAILED" || status === "TESTING");
  const isLive = deployment?.liveVersion === bundle.version;
  const address = `agents/${bundle.agentId}`;
  const publish = useChange(() => api.post("studio", `${address}/versions/${bundle.version}/publish`), {
    done: `Version ${bundle.version} is live`,
    refresh: ["studio"],
  });
  const goBack = useChange(
    () => api.put("studio", `${address}/deployment`, { ...deployment, liveVersion: bundle.version }),
    { done: `Version ${bundle.version} is live again`, refresh: ["studio"] },
  );
  return (
    <Card>
      <div className="flex flex-wrap items-center gap-3 px-4 py-3">
        <button
          aria-expanded={isOpen}
          onClick={() => setOpen(!isOpen)}
          className="flex min-w-0 flex-1 cursor-pointer items-center gap-2 text-left"
        >
          <ChevronRight
            className={cn("size-4 shrink-0 text-muted transition-transform", isOpen && "rotate-90")}
            aria-hidden
          />
          <span className="min-w-0">
            <span className="block truncate font-medium">
              Version {bundle.version}: {version.note}
            </span>
            <span className="block text-xs text-muted">
              {ago(version.createdAt)}
              {version.score !== null && `, ${Math.round(version.score * 100)}% of the runs passed`}
            </span>
          </span>
        </button>
        {isLive ? (
          <Badge tone="good">Live</Badge>
        ) : (
          <Badge tone={STATES[status].tone}>{STATES[status].text}</Badge>
        )}
        {status === "PASSED" && (
          <Button look="main" isBusy={publish.isPending} onClick={() => publish.mutate(undefined)}>
            Publish
          </Button>
        )}
        {status === "PUBLISHED" && !isLive && deployment && (
          <Button isBusy={goBack.isPending} onClick={() => goBack.mutate(undefined)}>
            Go back to this
          </Button>
        )}
      </div>
      {isOpen && <Results version={version} />}
    </Card>
  );
}

function Results({ version }: { version: AgentVersion }) {
  const results = new Map(version.report?.results.map((result) => [result.caseId, result]));
  return (
    <div className="border-t border-line px-4 py-3">
      {version.problems.length > 0 && (
        <ul className="mb-3 list-disc space-y-1 pl-5 text-bad">
          {version.problems.map((problem) => (
            <li key={problem}>{problem}</li>
          ))}
        </ul>
      )}
      <ul className="divide-y divide-line">
        {version.cases.map((item) => {
          const result = results.get(item.caseId);
          const isGood = !!result && result.passed === result.runs;
          return (
            <li key={item.caseId} className="py-2">
              <div className="flex items-center gap-3">
                <span className="min-w-0 flex-1 truncate">{item.name}</span>
                {item.isCritical && <span className="text-xs text-muted">critical</span>}
                {result ? (
                  <Badge tone={isGood ? "good" : "bad"}>
                    {result.passed} of {result.runs}
                  </Badge>
                ) : (
                  <LoaderCircle className="size-4 animate-spin text-muted" aria-label="Running" />
                )}
                {result?.exampleRunId && (
                  <Link href={`/runs/${result.exampleRunId}`} className="text-xs text-muted hover:underline">
                    See a run
                  </Link>
                )}
              </div>
              {result?.problems.map((problem) => (
                <p key={problem} className="text-xs text-bad">
                  {problem}
                </p>
              ))}
            </li>
          );
        })}
      </ul>
    </div>
  );
}
