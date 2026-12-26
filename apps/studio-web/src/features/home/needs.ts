import type { QualityAlert } from "@/features/quality/live-types";
import { nameOf, points } from "@/features/quality/metrics";
import type { AgentSummary, Approval } from "@/lib/types";

/** One thing that a person should look at. */
export interface Need {
  key: string;
  kind: "approval" | "quality" | "paused";
  title: string;
  text: string;
  href: string;
  since?: string;
}

interface Found {
  approvals: Approval[];
  alerts: QualityAlert[];
  agents: AgentSummary[];
}

/** Approvals come first, because an agent stands still until somebody answers. The oldest waits the longest. */
export function needsOf({ approvals, alerts, agents }: Found, roles: string[]): Need[] {
  const mine = approvals
    .filter((approval) => roles.includes(approval.approverRole))
    .sort((one, other) => one.createdAt.localeCompare(other.createdAt));
  return [
    ...mine.map(askOf),
    ...alerts.map(alertOf),
    ...agents.filter((agent) => agent.isPaused).map(pauseOf),
  ];
}

const askOf = (approval: Approval): Need => ({
  key: approval.approvalId,
  kind: "approval",
  title:
    approval.kind === "CHECK"
      ? `${approval.agentName} does not know if its action happened`
      : `${approval.agentName} asks for your yes`,
  text: actionOf(approval),
  href: "/approvals",
  since: approval.createdAt,
});

/** What the agent wants to do, with the values that matter: "refunds create, ticket id TK-1, amount 2400". */
function actionOf({ tool, arguments: values }: Approval): string {
  const facts = Object.entries(values)
    .filter(([, value]) => ["string", "number"].includes(typeof value))
    .map(([name, value]) => `${name} ${value}`);
  return [tool, ...facts]
    .join(", ")
    .replace(/[._]/g, " ")
    .replace(/^./, (first) => first.toUpperCase());
}

const alertOf = (alert: QualityAlert): Need => ({
  key: alert.alertId,
  kind: "quality",
  title: `${alert.agentName} got worse`,
  text: `${nameOf(alert.metric)} fell to ${points(alert.average)} of 100. You asked to know below ${points(alert.alertBelow)}.`,
  href: `/agents/${alert.agentId}/quality/real-runs`,
  since: alert.startedAt,
});

const pauseOf = (agent: AgentSummary): Need => ({
  key: agent.agentId,
  kind: "paused",
  title: `${agent.name} is paused`,
  text: "New work waits until somebody starts it again.",
  href: `/agents/${agent.agentId}`,
});

/** The answer to "how are things?" in one sentence. */
export function summaryOf(needs: number, others: number): string {
  if (needs > 0) return needs === 1 ? "One thing needs you." : `${needs} things need you.`;
  if (others > 0)
    return others === 1 ? "One action waits for a colleague." : `${others} actions wait for colleagues.`;
  return "Nothing needs you right now.";
}
