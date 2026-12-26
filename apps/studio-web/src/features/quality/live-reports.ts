import type { ReviewItem } from "./live-types";

const LOW = 0.7;
const LONGEST_QUOTE = 300;

/** What people and the judge did not like about a real run, in one line for the copilot. */
export function liveReport({ input, answer, scores, thumbs }: ReviewItem): string {
  const said = thumbs.filter((thumb) => !thumb.isGood && thumb.comment).map((thumb) => thumb.comment);
  const low = scores.filter((score) => score.score < LOW).map((score) => `${score.metric}: ${score.reason}`);
  const quotes = `Asked: ${input.slice(0, LONGEST_QUOTE)} Answered: ${(answer ?? "").slice(0, LONGEST_QUOTE)}`;
  return [quotes, ...said, ...low].join(" ");
}

/** A run that only checks the judge has nothing to fix. */
export function toFixIn(items: ReviewItem[]): string[] {
  return items.filter((item) => item.reason !== "CHECK_JUDGE").map(liveReport);
}
