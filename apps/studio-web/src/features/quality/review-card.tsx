import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import type { ReviewItem } from "./live-types";
import { nameOf, points } from "./metrics";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { Badge, Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";
import { ago, type Tone } from "@/lib/words";

const REASONS: Record<ReviewItem["reason"], { text: string; tone: Tone }> = {
  THUMBS_DOWN: { text: "Somebody did not like it", tone: "bad" },
  LOW_SCORE: { text: "Low score", tone: "warn" },
  CHECK_JUDGE: { text: "The judge liked it. Do you?", tone: "plain" },
};

/** One run to decide on: what was asked, what the agent said, and what others think. */
export function ReviewCard({ agentId, item }: { agentId: string; item: ReviewItem }) {
  const [comment, setComment] = useState("");
  const router = useRouter();
  const decide = useChange(
    (isGood: boolean) =>
      api.put("runtime", `runs/${item.runId}/review`, { isGood, comment: comment.trim() || null }),
    { done: "Saved", refresh: ["runtime"] },
  );
  const toTest = useChange(
    async () => {
      await api.post("studio", `agents/${agentId}/test-cases/from-run`, { runId: item.runId });
      await api.put("runtime", `runs/${item.runId}/review`, {
        isGood: false,
        comment: comment.trim() || null,
      });
    },
    {
      done: "Saved as a test case. Say what the right answer is, then confirm it",
      refresh: ["studio", "runtime"],
      then: () => router.push(`/agents/${agentId}/quality/cases`),
    },
  );
  const reason = REASONS[item.reason];
  return (
    <Card className="space-y-3 p-4">
      <div className="flex flex-wrap items-center gap-2 text-xs text-muted">
        <Badge tone={reason.tone}>{reason.text}</Badge>
        Version {item.version}, {ago(item.createdAt)}
        <Link className="ml-auto text-accent underline" href={`/runs/${item.runId}`}>
          Every step
        </Link>
      </div>
      <Text title="Asked">{item.input}</Text>
      <Text title="The agent said">{item.answer ?? "Nothing"}</Text>
      <Views item={item} />
      <div className="flex flex-wrap items-center gap-2 border-t border-line pt-3">
        <div className="min-w-48 flex-1">
          <Input
            aria-label="Your comment"
            placeholder="Why? (you can leave this out)"
            maxLength={1000}
            value={comment}
            onChange={(event) => setComment(event.target.value)}
          />
        </div>
        <Button isBusy={decide.isPending} onClick={() => decide.mutate(true)}>
          Good
        </Button>
        <Button isBusy={decide.isPending} onClick={() => decide.mutate(false)}>
          Not good
        </Button>
        <Button isBusy={toTest.isPending} onClick={() => toTest.mutate(undefined)}>
          Not good, make a test case
        </Button>
      </div>
    </Card>
  );
}

function Text({ title, children }: { title: string; children: string }) {
  return (
    <div>
      <p className="text-xs font-medium text-muted">{title}</p>
      <p className="line-clamp-6 break-words whitespace-pre-wrap">{children}</p>
    </div>
  );
}

/** What people wrote stands before what the judge says. The weakest metric speaks for the judge. */
function Views({ item }: { item: ReviewItem }) {
  const comments = item.thumbs.filter((thumb) => thumb.comment);
  const weakest = item.scores[0];
  if (comments.length === 0 && !weakest) return null;
  return (
    <ul className="space-y-1 rounded-md bg-sunken px-3 py-2 text-sm">
      {comments.map((thumb) => (
        <li key={thumb.userId}>
          <span className="font-medium">{thumb.name}:</span> {thumb.comment}
        </li>
      ))}
      {weakest && (
        <li>
          <span className="font-medium">
            AI judge, {nameOf(weakest.metric)}, {points(weakest.score)} of 100:
          </span>{" "}
          {weakest.reason}
        </li>
      )}
    </ul>
  );
}
