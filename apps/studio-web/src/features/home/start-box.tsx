import { useRouter } from "next/navigation";
import { useState } from "react";
import { ArrowRight } from "lucide-react";
import { nextWish } from "@/features/plan/next-wish";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";

const IDEAS = [
  {
    title: "Check invoices",
    wish: "Check each supplier invoice against its purchase order, and prepare the payment if they match",
  },
  {
    title: "Answer staff questions",
    wish: "Answer questions of colleagues about leave and travel from our policies",
  },
  {
    title: "Watch for late payments",
    wish: "Look every morning for invoices that are overdue, and tell me which ones are new",
  },
];

/** The first step to a new agent, where everybody starts the day. */
export function StartBox() {
  const [wish, setWish] = useState("");
  const router = useRouter();
  return (
    <form
      aria-label="New agent"
      onSubmit={(event) => {
        event.preventDefault();
        nextWish.leave(wish.trim());
        router.push("/agents/new");
      }}
    >
      <div className="rounded-xl border border-line bg-surface p-2 focus-within:border-accent">
        <Textarea
          required
          aria-label="What should a new agent do?"
          placeholder="What work should an agent take over?"
          className="min-h-16 resize-none border-0 bg-transparent text-base outline-none!"
          maxLength={8000}
          value={wish}
          onChange={(event) => setWish(event.target.value)}
        />
        <div className="flex flex-wrap items-center gap-1 pt-1">
          {IDEAS.map((idea) => (
            <Button key={idea.title} look="quiet" small onClick={() => setWish(idea.wish)}>
              {idea.title}
            </Button>
          ))}
          <Button look="main" type="submit" className="ml-auto" disabled={!wish.trim()}>
            Make a plan <ArrowRight className="size-4" aria-hidden />
          </Button>
        </div>
      </div>
    </form>
  );
}
