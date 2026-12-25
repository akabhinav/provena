import type { MetricScore } from "@/lib/types";

export interface LiveCheck {
  /** How many of 100 runs are measured. */
  share: number;
  /** From 0 to 1. Without it, nobody is told. */
  alertBelow: number | null;
}
export interface QualityAlert {
  alertId: string;
  agentId: string;
  agentName: string;
  metric: string;
  average: number;
  alertBelow: number;
  startedAt: string;
}
export interface MetricSummary {
  metric: string;
  average: number;
  runs: number;
  minScore: number | null;
  weakestRunId: string;
  weakestScore: number;
  reason: string;
}
export interface DayScore {
  day: string;
  metric: string;
  average: number;
  runs: number;
}
export interface LiveQuality {
  check: LiveCheck;
  metrics: MetricSummary[];
  days: DayScore[];
}
export interface Opinion {
  userId: string;
  name: string;
  isGood: boolean;
  comment: string | null;
  createdAt: string;
}
export interface RunOpinions {
  mine: Opinion | null;
  thumbs: Opinion[];
  review: Opinion | null;
}
export interface Agreement {
  both: number;
  tooKind: number;
  tooStrict: number;
}
export interface ReviewItem {
  runId: string;
  version: number;
  createdAt: string;
  reason: "THUMBS_DOWN" | "LOW_SCORE" | "CHECK_JUDGE";
  input: string;
  answer: string | null;
  scores: MetricScore[];
  thumbs: Opinion[];
}
export interface ReviewBoard {
  thumbsUp: number;
  thumbsDown: number;
  agreement: Agreement;
  waiting: ReviewItem[];
}
