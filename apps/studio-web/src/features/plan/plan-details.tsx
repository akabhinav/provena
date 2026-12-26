import { Ban, CircleCheck, ListOrdered, ShieldCheck, type LucideIcon } from "lucide-react";
import type { ReactNode } from "react";
import type { Design } from "./types";
import { Card, Code } from "@/components/ui/parts";
import type { AgentSpec, Tool, ToolGrant } from "@/lib/types";
import { AUTONOMY_WORDS, money, TYPE_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

/** The words come from the planner. What the agent may touch is read from the design itself. */
export function PlanDetails({ design: { words, spec } }: { design: Design }) {
  return (
    <>
      <div className="grid gap-3 sm:grid-cols-2">
        <Block icon={ListOrdered} title="What it does">
          <ol className="list-decimal space-y-1 pl-4">
            {words.does.map((step) => (
              <li key={step}>{step}</li>
            ))}
          </ol>
        </Block>
        <Block icon={Ban} title="What it never does">
          <ul className="list-disc space-y-1 pl-4">
            {words.never.map((rule) => (
              <li key={rule}>{rule}</li>
            ))}
          </ul>
        </Block>
        <Block icon={ShieldCheck} title="What it may touch">
          <Rights spec={spec} />
        </Block>
        <Block icon={CircleCheck} title="Done well when">
          <p>{words.doneWhen}</p>
          <p className="mt-2 text-muted">
            It starts by suggesting only: a person confirms each change until you let it work alone.
          </p>
        </Block>
      </div>
      <Instructions spec={spec} />
    </>
  );
}

function Rights({ spec }: { spec: AgentSpec }) {
  const catalog = useRead<Tool[]>("tools", "tools").data;
  const { limits, tools = [], knowledge = [], team = [] } = spec;
  return (
    <ul className="space-y-1.5">
      {tools.map((grant) => (
        <li key={grant.name}>
          <span className="font-mono text-xs">{grant.name}</span>
          <span className="block text-xs text-muted">
            {rightOf(
              grant,
              catalog?.find((tool) => tool.name === grant.name),
            )}
          </span>
        </li>
      ))}
      {knowledge.length > 0 && <li>Reads the documents in {knowledge.join(", ")}</li>}
      {team.length > 0 && <li>Works with {team.map((member) => member.agent).join(", ")}</li>}
      {tools.length + knowledge.length + team.length === 0 && <li>No app and no documents yet</li>}
      <li className="text-xs text-muted">
        {TYPE_WORDS[spec.type].title}. At most {money(limits.cost.amount, limits.cost.currency)} and{" "}
        {limits.minutes} minutes for each task.
      </li>
    </ul>
  );
}

function rightOf({ autonomy, approver, acts_alone_up_to: limit }: ToolGrant, tool?: Tool): string {
  if (tool?.risk === "read") return "Only reads";
  const who = approver ? `, ${approver.replace("role:", "")} decides` : "";
  const alone = limit ? `, alone up to ${money(limit.max, limit.currency)}` : "";
  return `${AUTONOMY_WORDS[autonomy]}${alone}${who}`;
}

function Instructions({ spec }: { spec: AgentSpec }) {
  return (
    <details className="rounded-lg border border-line bg-surface px-4 py-3">
      <summary className="cursor-pointer font-medium">Its instructions, word by word</summary>
      <div className="mt-3 space-y-3">
        <Code>{spec.role}</Code>
        {spec.skills?.map((skill) => (
          <div key={skill.name}>
            <p className="mb-1">
              <span className="font-medium">Skill: {skill.name}</span>{" "}
              <span className="text-muted">Used when {skill.when}</span>
            </p>
            <Code>{skill.text}</Code>
          </div>
        ))}
      </div>
    </details>
  );
}

function Block({ icon: Icon, title, children }: { icon: LucideIcon; title: string; children: ReactNode }) {
  return (
    <Card className="p-4">
      <h2 className="mb-2 flex items-center gap-2 font-semibold">
        <Icon className="size-4 text-accent" aria-hidden /> {title}
      </h2>
      {children}
    </Card>
  );
}
