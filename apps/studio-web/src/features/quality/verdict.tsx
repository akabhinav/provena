import Link from "next/link";
import { CircleAlert, CircleCheck, LoaderCircle, type LucideIcon } from "lucide-react";
import { testedCases, toFix } from "./summary";
import { Card } from "@/components/ui/parts";
import { cn } from "@/lib/cn";
import type { AgentVersion } from "@/lib/types";
import { ago } from "@/lib/words";

interface Look {
  icon: LucideIcon;
  look: string;
  title: string;
  text: string;
}

/** The first thing people read: is this agent good enough, in one sentence. */
export function Verdict({ version, isLive }: { version: AgentVersion; isLive: boolean }) {
  const { icon: Icon, look, title, text } = lookOf(version, isLive);
  return (
    <Card className="flex items-start gap-4 p-5">
      <span className={cn("rounded-full p-2.5", look)}>
        <Icon className={cn("size-6", version.status === "TESTING" && "animate-spin")} aria-hidden />
      </span>
      <div className="min-w-0">
        <p className="text-lg font-semibold text-balance">{title}</p>
        <p className="text-muted">{text}</p>
        {version.status === "PASSED" && (
          <Link
            className="mt-1 inline-block text-accent underline"
            href={`/agents/${version.bundle.agentId}/releases`}
          >
            Publish it
          </Link>
        )}
        <p className="mt-1 text-xs text-muted">
          {version.note}. Tested {ago(version.createdAt)}.
        </p>
      </div>
    </Card>
  );
}

function lookOf(version: AgentVersion, isLive: boolean): Look {
  const name = `Version ${version.bundle.version}`;
  const done = testedCases(version).length;
  if (version.status === "TESTING") {
    return {
      icon: LoaderCircle,
      look: "bg-accent-soft text-accent",
      title: `${name} is being tested`,
      text: `${done} of ${version.cases.length} cases are done.`,
    };
  }
  const share = Math.round((version.score ?? 0) * 100);
  const needed = Math.round((version.bundle.spec.release?.min_score ?? 0.9) * 100);
  if (version.status === "FAILED") {
    return {
      icon: CircleAlert,
      look: "bg-bad-soft text-bad",
      title: `${name} is not good enough yet`,
      text: `${share}% of its test runs went well, and ${needed}% must. Critical cases must always work.`,
    };
  }
  const open = toFix(version).length;
  return {
    icon: CircleCheck,
    look: "bg-good-soft text-good",
    title: isLive ? `${name} is live and passed its tests` : `${name} is good enough to publish`,
    text:
      `${share}% of its test runs went well. ` +
      (open ? `${open === 1 ? "1 case" : `${open} cases`} could still be better.` : "Nothing needs a fix."),
  };
}
