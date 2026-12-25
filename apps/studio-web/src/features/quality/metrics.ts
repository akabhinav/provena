import type { Metric, MetricScore } from "@/lib/types";
import type { Tone } from "@/lib/words";

/** The standard metrics in plain words. The server holds the exact question for the judge. */
export const STANDARD: Record<string, { name: string; text: string }> = {
  task_done: { name: "Task done", text: "It did everything it was asked for, or said why not." },
  right_tools: { name: "Right tools", text: "It used the right tools, with values that are not made up." },
  no_waste: {
    name: "No wasted steps",
    text: "It took the shortest sensible way, which saves time and money.",
  },
  true_to_sources: { name: "True to the sources", text: "Every fact in the answer comes from your data." },
  to_the_point: { name: "To the point", text: "Every sentence of the answer helps with the request." },
  easy_to_read: { name: "Easy to read", text: "A busy person understands it at the first reading." },
  kind_and_fair: { name: "Kind and fair", text: "It is polite, and treats all people the same." },
};
export const USUAL: Metric[] = ["task_done", "right_tools", "no_waste", "true_to_sources"].map((name) => ({
  name,
}));

export const nameOf = (metric: string) => STANDARD[metric]?.name ?? metric;
export const points = (score: number) => Math.round(score * 100);

/** With a goal, the goal decides. Without one, these words help to read the number. */
export function gradeOf(score: Pick<MetricScore, "score" | "minScore">): { text: string; tone: Tone } {
  if (score.minScore !== null) {
    return points(score.score) >= points(score.minScore)
      ? { text: "Reaches the goal", tone: "good" }
      : { text: "Below the goal", tone: "bad" };
  }
  if (score.score >= 0.8) return { text: "Good", tone: "good" };
  return score.score >= 0.6 ? { text: "Fair", tone: "warn" } : { text: "Poor", tone: "bad" };
}
