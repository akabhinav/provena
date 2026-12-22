"use client";

import { useState } from "react";
import { Pin, Search } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { CollectionView } from "@/lib/types";
import { useChange } from "@/lib/use-api";

interface Passage {
  id: string;
  title: string;
  text: string;
  score: number;
}

/** The same search that agents use. A good result can be kept as a test for every later load. */
export function TrySearch({ view }: { view: CollectionView }) {
  const { collectionId, name } = view.collection;
  const [query, setQuery] = useState("");
  const search = useChange((text: string) =>
    api.post<{ passages: Passage[] }>("knowledge", "search", { collections: [name], query: text, limit: 5 }),
  );
  const keep = useChange(
    (title: string) => {
      const sourceId = view.sources.find((source) => source.title === title)?.sourceId;
      return api.post("knowledge", `collections/${collectionId}/tests`, { question: query, sourceId });
    },
    { done: "From now on, a load goes live only if this question finds this source", refresh: ["knowledge"] },
  );
  const found = search.data?.passages;
  return (
    <section>
      <h2 className="mb-3 text-base font-semibold">Try a search</h2>
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          search.mutate(query);
        }}
      >
        <Input
          required
          aria-label="Question"
          placeholder="How many days of paid leave?"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
        />
        <Button type="submit" isBusy={search.isPending}>
          <Search className="size-4" aria-hidden /> Search
        </Button>
      </form>
      {found?.length === 0 && (
        <p className="mt-3 text-muted">Nothing fits. An agent would say that it does not know.</p>
      )}
      <ul className="mt-3 space-y-2">
        {found?.map((passage) => (
          <li key={passage.id}>
            <Card className="p-3">
              <div className="flex items-center gap-3">
                <span className="min-w-0 flex-1 truncate font-medium">{passage.title}</span>
                <span className="text-xs text-muted tabular-nums">
                  {Math.round(passage.score * 100)}% alike
                </span>
                <Button small look="quiet" onClick={() => keep.mutate(passage.title)}>
                  <Pin className="size-3.5" aria-hidden /> Keep as a test
                </Button>
              </div>
              <p className="mt-1 whitespace-pre-wrap text-muted">{passage.text}</p>
            </Card>
          </li>
        ))}
      </ul>
    </section>
  );
}
