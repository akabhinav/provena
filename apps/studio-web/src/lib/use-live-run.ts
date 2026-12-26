"use client";

import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import type { RunDetails } from "./types";
import { useRead } from "./use-api";

const OVER = ["FINISHED", "FAILED", "STOPPED"];
/** If the live line breaks, the page still looks for news this often. */
const SLOW_LOOK = 5_000;

export const isOver = (run?: RunDetails) => !!run && OVER.includes(run.run.status);

interface News {
  type: "STATUS" | "STEP" | "APPROVAL" | "DRAFT";
  key: string;
  status: string;
  text: string | null;
}

/** Reads a run and keeps it fresh. News comes over a live line, and the saved run is the truth. */
export function useLiveRun(runId: string | undefined) {
  const client = useQueryClient();
  const path = `runs/${runId}`;
  const query = useRead<RunDetails>("runtime", path, { when: !!runId, every: SLOW_LOOK });
  const done = isOver(query.data);
  const [draft, setDraft] = useState<{ key: string; text: string }>();
  useEffect(() => {
    if (!runId || done) return;
    const line = new EventSource(`/api/runtime/runs/${runId}/events`);
    line.onmessage = (event: MessageEvent<string>) => {
      const news = JSON.parse(event.data) as News;
      if (news.type === "DRAFT")
        setDraft((before) => ({
          key: news.key,
          text: news.status === "again" ? "" : (before?.text ?? "") + (news.text ?? ""),
        }));
      else void client.invalidateQueries({ queryKey: ["runtime", `runs/${runId}`] });
    };
    // The browser would try forever. The slow look above takes over instead.
    line.onerror = () => line.close();
    return () => line.close();
  }, [runId, done, client]);
  return { ...query, draft: isStillWritten(draft?.key, query.data) ? draft?.text : undefined };
}

/** Words before a tool call are no answer, so they go away once the agent does something else. */
function isStillWritten(key?: string, run?: RunDetails): boolean {
  const steps = run?.steps ?? [];
  return !!key && !run?.answer && (steps.at(-1)?.key === key || !steps.some((step) => step.key === key));
}
