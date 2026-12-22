"use client";

import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import type { RunDetails } from "./types";
import { useRead } from "./use-api";

const OVER = ["FINISHED", "FAILED", "STOPPED"];
/** If the live line breaks, the page still looks for news this often. */
const SLOW_LOOK = 5_000;

export const isOver = (run?: RunDetails) => !!run && OVER.includes(run.run.status);

/** Reads a run and keeps it fresh. News comes over a live line, and the saved run is the truth. */
export function useLiveRun(runId: string | undefined) {
  const client = useQueryClient();
  const path = `runs/${runId}`;
  const query = useRead<RunDetails>("runtime", path, { when: !!runId, every: SLOW_LOOK });
  const done = isOver(query.data);
  useEffect(() => {
    if (!runId || done) return;
    const line = new EventSource(`/api/runtime/runs/${runId}/events`);
    line.onmessage = () => void client.invalidateQueries({ queryKey: ["runtime", `runs/${runId}`] });
    // The browser would try forever. The slow look above takes over instead.
    line.onerror = () => line.close();
    return () => line.close();
  }, [runId, done, client]);
  return query;
}
