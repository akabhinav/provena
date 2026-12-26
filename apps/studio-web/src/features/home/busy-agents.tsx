import Link from "next/link";
import { Head } from "./week";
import type { AgentValue } from "@/features/value/types";
import { Card } from "@/components/ui/parts";
import type { AgentSummary } from "@/lib/types";

const SHOWN = 6;

/** The live agents, and first the ones that did the most in the last week. */
export function BusyAgents({ agents, values }: { agents: AgentSummary[]; values: AgentValue[] }) {
  const cases = new Map(values.map(({ work }) => [work.agentId, work.cases]));
  const casesOf = (agent: AgentSummary) => cases.get(agent.agentId) ?? 0;
  const live = agents
    .filter((agent) => agent.liveVersion !== null)
    .sort((one, other) => casesOf(other) - casesOf(one));
  if (live.length === 0) return null;
  return (
    <section>
      <Head title="Agents at work" href="/agents" link={`All ${agents.length}`} />
      <Card>
        <ul className="divide-y divide-line">
          {live.slice(0, SHOWN).map((agent) => (
            <li key={agent.agentId}>
              <Link href={`/agents/${agent.agentId}/try`} className="block px-4 py-2.5 hover:bg-sunken">
                <span className="block truncate font-medium">{agent.name}</span>
                <span className="block truncate text-xs text-muted">
                  {wayOf(agent)}
                  {casesOf(agent) > 0 && `, ${casesOf(agent).toLocaleString("en-IN")} done this week`}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      </Card>
    </section>
  );
}

function wayOf(agent: AgentSummary): string {
  if (agent.isPaused) return "Paused";
  return agent.mode === "live" ? "Acts alone within its limits" : "Suggests to people";
}
