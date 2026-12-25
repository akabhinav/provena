import type { Agreement } from "./live-types";
import type { Tone } from "@/lib/words";

const FEWEST = 10;
const GOOD = 85;

/** Says in one sentence if people can rely on the judge. */
export function trustIn({ both, tooKind, tooStrict }: Agreement): {
  title: string;
  text: string;
  tone: Tone;
} {
  if (both === 0) {
    return {
      title: "Not known yet",
      text: "Look at a few runs below. Then you see how often the judge says the same as your people.",
      tone: "plain",
    };
  }
  const same = Math.round(((both - tooKind - tooStrict) / both) * 100);
  const counted = `${both} ${both === 1 ? "run" : "runs"} seen by both`;
  if (both < FEWEST) {
    return {
      title: `${same}% the same`,
      text: `Only ${counted}. From ${FEWEST} on, this number means something.`,
      tone: "plain",
    };
  }
  if (same >= GOOD) {
    return { title: `${same}% the same`, text: `You can rely on the judge. ${counted}.`, tone: "good" };
  }
  const why =
    tooKind >= tooStrict
      ? "It is often too kind. Say more clearly in your metrics what costs points."
      : "It is often too strict. Say more clearly in your metrics what is good enough.";
  return { title: `${same}% the same`, text: `${why} ${counted}.`, tone: "warn" };
}
