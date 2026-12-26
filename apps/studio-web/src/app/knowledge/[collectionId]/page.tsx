"use client";

import { useParams } from "next/navigation";
import { RefreshCw, Trash2 } from "lucide-react";
import { LoadPlan } from "@/features/knowledge/load-plan";
import { Sources } from "@/features/knowledge/sources";
import { TrySearch } from "@/features/knowledge/try-search";
import { Button } from "@/components/ui/button";
import { Badge, Card, Loading, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { CollectionView } from "@/lib/types";
import { ago } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

export default function CollectionPage() {
  const { collectionId } = useParams<{ collectionId: string }>();
  const path = `collections/${collectionId}`;
  const { data, error } = useRead<CollectionView>("knowledge", path, {
    every: 3_000,
    until: ({ collection }) => !collection.isLoading,
  });
  const load = useChange(() => api.post("knowledge", `${path}/load`), {
    done: "Everything is loaded again",
    refresh: ["knowledge"],
  });
  if (!data) {
    return (
      <div className="p-8">
        <Loading error={error} />
      </div>
    );
  }
  return (
    <div className="mx-auto max-w-4xl space-y-8 p-6 lg:p-8">
      <PageHead title={data.collection.name} text={data.collection.description}>
        {data.collection.isLoading && <Badge tone="accent">Loading</Badge>}
        <LoadPlan view={data} />
        <Button isBusy={load.isPending} onClick={() => load.mutate(undefined)}>
          <RefreshCw className="size-4" aria-hidden /> Load again
        </Button>
      </PageHead>
      <Sources view={data} />
      {data.collection.passages > 0 && <TrySearch view={data} />}
      <Tests view={data} />
      <Loads view={data} />
    </div>
  );
}

function Tests({ view }: { view: CollectionView }) {
  const remove = useChange((testId: string) => api.delete("knowledge", `search-tests/${testId}`), {
    refresh: ["knowledge"],
  });
  if (view.tests.length === 0) return null;
  const titles = new Map(view.sources.map((source) => [source.sourceId, source.title]));
  return (
    <section>
      <h2 className="mb-3 text-base font-semibold">Search tests</h2>
      <Card>
        <ul className="divide-y divide-line">
          {view.tests.map((test) => (
            <li key={test.testId} className="flex items-center gap-3 px-4 py-2.5">
              <span className="min-w-0 flex-1 truncate">{test.question}</span>
              <span className="text-xs text-muted">must find {titles.get(test.sourceId)}</span>
              <Button
                small
                look="quiet"
                aria-label="Remove this test"
                onClick={() => remove.mutate(test.testId)}
              >
                <Trash2 className="size-4" />
              </Button>
            </li>
          ))}
        </ul>
      </Card>
    </section>
  );
}

function Loads({ view }: { view: CollectionView }) {
  if (view.snapshots.length === 0) return null;
  return (
    <section>
      <h2 className="mb-3 text-base font-semibold">Loads</h2>
      <Card>
        <ul className="divide-y divide-line">
          {view.snapshots.slice(0, 5).map((snapshot) => (
            <li key={snapshot.snapshotId} className="flex items-center gap-3 px-4 py-2.5">
              <span className="min-w-0 flex-1 text-muted">
                {snapshot.problems.join(", ") || ago(snapshot.createdAt)}
              </span>
              {snapshot.isLive && <Badge tone="good">Live</Badge>}
              {snapshot.status === "REFUSED" && <Badge tone="bad">Not used</Badge>}
            </li>
          ))}
        </ul>
      </Card>
    </section>
  );
}
