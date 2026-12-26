import { type Action, type DecidedApproval, valuesOf, VERDICTS } from "./facts";
import { actionWords } from "./action-words";
import type { AuditEvent } from "./use-audit";
import type { AgentSummary } from "@/lib/types";

type NameOf = (id: string) => string;

const timeOf = (time: string) => `${time.slice(0, 10)} ${time.slice(11, 19)}`;

export function agentRows(agents: AgentSummary[]): string[][] {
  const live = agents.filter((agent) => agent.liveVersion !== null);
  return [
    ["Agent", "Version", "May act", "State"],
    ...live.map((agent) => [
      agent.name,
      String(agent.liveVersion),
      agent.mode === "live" ? "Alone, within its limits" : "Only after a person says yes",
      agent.isPaused ? "Paused" : "At work",
    ]),
  ];
}

export function decisionRows(decisions: DecidedApproval[], nameOf: NameOf): string[][] {
  return [
    ["Time", "Agent", "Action", "Values", "Why it asked", "Decided by", "Decision", "Comment"],
    ...decisions.map(({ approval, decidedAt }) => [
      timeOf(decidedAt),
      `${approval.agentName}, version ${approval.agentVersion}`,
      approval.tool,
      valuesOf(approval.arguments),
      approval.reason,
      nameOf(approval.decidedBy ?? ""),
      VERDICTS[approval.verdict ?? ""] ?? approval.verdict ?? "",
      approval.comment ?? "",
    ]),
  ];
}

export function actionRows(actions: Action[], agentNameOf: NameOf): string[][] {
  return [
    ["Time", "Agent", "Action", "Values", "Allowed by", "Result", "Run"],
    ...actions.map((action) => [
      timeOf(action.sentAt),
      agentNameOf(action.agentId),
      action.tool,
      action.values,
      action.byPerson ? "A person" : "The limits of the agent",
      action.result,
      action.runId,
    ]),
  ];
}

export function eventRows(events: AuditEvent[], nameOf: NameOf): string[][] {
  return [
    ["Time", "Who", "What", "About", "Details"],
    ...events.map((event) => [
      timeOf(event.happenedAt),
      nameOf(event.actor),
      actionWords(event.action),
      event.subject,
      valuesOf(event.details),
    ]),
  ];
}
