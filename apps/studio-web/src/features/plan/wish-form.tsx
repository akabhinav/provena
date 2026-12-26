import { useState } from "react";
import { Sparkles } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";

const IDEAS = [
  "Check each supplier invoice against its purchase order, and prepare the payment if they match",
  "Answer questions of colleagues about leave and travel from our policies",
  "Look every morning for invoices that are overdue, and tell me which ones are new",
];

interface Props {
  first: string;
  isBusy: boolean;
  onSend: (wish: string) => void;
}

/** One question to begin with. Everything else follows from the answer. */
export function WishForm({ first, isBusy, onSend }: Props) {
  const [wish, setWish] = useState(first);
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        onSend(wish.trim());
      }}
    >
      <div className="rounded-xl border border-line bg-surface p-3 shadow-sm focus-within:border-accent">
        <Textarea
          autoFocus
          required
          aria-label="What should the agent do?"
          className="min-h-28 border-0 bg-transparent text-base outline-none!"
          maxLength={8000}
          value={wish}
          placeholder="Say it as you would to a new colleague: what comes in, what should come out, and what must never happen."
          onChange={(event) => setWish(event.target.value)}
        />
        <div className="flex items-center justify-between gap-3 pt-2">
          <p className="pl-3 text-xs text-muted">
            {isBusy ? "Making a plan. This can take a minute." : "You see a plan first. Nothing is made yet."}
          </p>
          <Button look="main" type="submit" isBusy={isBusy} disabled={!wish.trim()}>
            <Sparkles className="size-4" aria-hidden /> Make a plan
          </Button>
        </div>
      </div>
      <p className="pl-3 text-xs font-medium text-muted">Or take one of these ideas</p>
      <ul className="space-y-1.5" aria-label="Ideas">
        {IDEAS.map((idea) => (
          <li key={idea}>
            <button
              type="button"
              className="cursor-pointer rounded-md px-3 py-1 text-left text-muted hover:bg-sunken hover:text-ink"
              onClick={() => setWish(idea)}
            >
              {idea}
            </button>
          </li>
        ))}
      </ul>
    </form>
  );
}
