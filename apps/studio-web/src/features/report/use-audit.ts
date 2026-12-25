import { useQueries } from "@tanstack/react-query";
import { api } from "@/lib/api";
import { useRead } from "@/lib/use-api";

export interface AuditEvent {
  happenedAt: string;
  actor: string;
  action: string;
  subject: string;
  details: Record<string, unknown>;
}

const SERVICES = ["studio", "runtime", "tools", "models", "knowledge"] as const;
/** Each service gives at most this many rows. Then the days do not fit in one report. */
export const MOST_EVENTS = 10_000;

/** Each service keeps its own part of the log. Here they are one list, newest first. */
export function useAudit(from: string, to: string) {
  const parts = useQueries({
    queries: SERVICES.map((service) => ({
      queryKey: [service, "audit", from, to],
      queryFn: () => api.get<AuditEvent[]>(service, `audit?from=${from}&to=${to}`),
    })),
  });
  return {
    events: parts
      .flatMap((part) => part.data ?? [])
      .sort((one, other) => other.happenedAt.localeCompare(one.happenedAt)),
    isReady: parts.every((part) => part.data),
    isCut: parts.some((part) => (part.data?.length ?? 0) >= MOST_EVENTS),
    error: parts.find((part) => part.error)?.error,
  };
}

/** The log keeps IDs, as names can change. People read names. */
export function useNames(): (userId: string) => string {
  const people = useRead<{ userId: string; name: string }[]>("studio", "people").data ?? [];
  const names = new Map(people.map((person) => [person.userId, person.name]));
  return (userId) => names.get(userId) ?? userId;
}

export const dayOf = (time: number) => new Date(time).toISOString().slice(0, 10);
