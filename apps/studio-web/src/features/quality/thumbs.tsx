import { useState } from "react";
import { ThumbsDown, ThumbsUp } from "lucide-react";
import type { RunOpinions } from "./live-types";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import { useChange, useRead } from "@/lib/use-api";

/** One click says if an answer helped. After a thumb down, one line can say why. */
export function Thumbs({ runId, isOver }: { runId: string; isOver: boolean }) {
  const mine = useRead<RunOpinions>("runtime", `runs/${runId}/opinions`, { when: isOver }).data?.mine;
  const [why, setWhy] = useState("");
  const [isAsking, setAsking] = useState(false);
  const give = useChange(
    (opinion: { isGood: boolean; comment: string | null }) =>
      api.put("runtime", `runs/${runId}/thumb`, opinion),
    { refresh: ["runtime"] },
  );
  const press = (isGood: boolean) => {
    setAsking(!isGood);
    give.mutate({ isGood, comment: null });
  };
  if (!isOver) return null;
  return (
    <div className="space-y-2">
      <div className="flex items-center gap-1" role="group" aria-label="Did this help?">
        <span className="mr-1 text-xs text-muted">{mine ? "Thank you" : "Did this help?"}</span>
        <Button
          small
          look="quiet"
          aria-label="Yes"
          aria-pressed={mine?.isGood === true}
          onClick={() => press(true)}
        >
          <ThumbsUp className={cn("size-4", mine?.isGood === true && "fill-current text-good")} />
        </Button>
        <Button
          small
          look="quiet"
          aria-label="No"
          aria-pressed={mine?.isGood === false}
          onClick={() => press(false)}
        >
          <ThumbsDown className={cn("size-4", mine?.isGood === false && "fill-current text-bad")} />
        </Button>
      </div>
      {isAsking && (
        <form
          className="flex max-w-md gap-2"
          onSubmit={(event) => {
            event.preventDefault();
            give.mutate({ isGood: false, comment: why.trim() || null });
            setAsking(false);
          }}
        >
          <Input
            aria-label="What was wrong?"
            maxLength={1000}
            placeholder="What was wrong? (you can leave this out)"
            value={why}
            onChange={(event) => setWhy(event.target.value)}
          />
          <Button type="submit">Send</Button>
        </form>
      )}
    </div>
  );
}
