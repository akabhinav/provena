import type { AuditEvent } from "./use-audit";
import type { Approval } from "@/lib/types";

export interface DecidedApproval {
  approval: Approval;
  decidedAt: string;
}
export interface Action {
  sentAt: string;
  tool: string;
  agentId: string;
  runId: string;
  values: string;
  byPerson: boolean;
  result: string;
}

const RESULTS: Record<string, string> = {
  finished: "Done",
  failed: "Refused by the app",
  needs_check: "A person had to check",
};
export const VERDICTS: Record<string, string> = {
  approved: "Approved",
  edited: "Approved with changes",
  rejected: "Refused",
  happened: "It happened",
  never_happened: "It did not happen",
  expired: "Nobody decided in time",
};

/** Joins the two rows of each action: one from before the app was called, one from after. */
export function actionsIn(events: AuditEvent[]): Action[] {
  const results = new Map(
    events
      .filter((event) => event.action === "tool.finish")
      .map((event) => [text(event.details.callId), text(event.details.status)]),
  );
  return events
    .filter((event) => event.action === "tool.send")
    .map(({ happenedAt, subject, details }) => {
      const result = results.get(text(details.callId));
      return {
        sentAt: happenedAt,
        tool: subject,
        agentId: text(details.agentId),
        runId: text(details.runId),
        values: valuesOf(details.arguments),
        byPerson: details.approvedByPerson === true,
        result: result ? (RESULTS[result] ?? result) : "No answer yet",
      };
    });
}

/** Changes that people made to the agents, the tools and the settings. */
export function changesIn(events: AuditEvent[]): AuditEvent[] {
  const other = ["tool.send", "tool.finish"];
  return events.filter((event) => !other.includes(event.action) && !event.action.startsWith("approval."));
}

export function valuesOf(values: unknown): string {
  if (typeof values !== "object" || values === null) return text(values);
  return Object.entries(values)
    .map(([name, value]) => `${name}: ${typeof value === "string" ? value : JSON.stringify(value)}`)
    .join(", ");
}

const text = (value: unknown) => (value === undefined || value === null ? "" : String(value));
