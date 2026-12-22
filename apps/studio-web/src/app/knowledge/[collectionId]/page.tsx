"use client";

import { useParams } from "next/navigation";
import { useRef, useState } from "react";
import { Globe, RefreshCw, Trash2, Upload } from "lucide-react";
import { TrySearch } from "@/features/knowledge/try-search";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { Badge, Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { CollectionView } from "@/lib/types";
import { ago } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

export default function CollectionPage() {
  const { collectionId } = useParams<{ collectionId: string }>();
  const path = `collections/${collectionId}`;
  const { data, error } = useRead<CollectionView>("knowledge", path, { every: 3_000 });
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

function Sources({ view }: { view: CollectionView }) {
  const path = `collections/${view.collection.collectionId}`;
  const file = useRef<HTMLInputElement>(null);
  const [address, setAddress] = useState("");
  const upload = useChange(
    async (files: File[]) => {
      for (const item of files) {
        const form = new FormData();
        form.set("file", item);
        await api.post("knowledge", `${path}/files`, form);
      }
    },
    { done: "The files are loading", refresh: ["knowledge"] },
  );
  const addPage = useChange(() => api.post("knowledge", `${path}/pages`, { address }), {
    done: "The page is loading",
    refresh: ["knowledge"],
    then: () => setAddress(""),
  });
  const remove = useChange((sourceId: string) => api.delete("knowledge", `sources/${sourceId}`), {
    done: "The source is gone from every search",
    refresh: ["knowledge"],
  });
  return (
    <section>
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <h2 className="mr-auto text-base font-semibold">Sources</h2>
        <form
          className="flex gap-2"
          onSubmit={(event) => {
            event.preventDefault();
            addPage.mutate(undefined);
          }}
        >
          <Input
            type="url"
            required
            aria-label="Address of a web page"
            placeholder="https://"
            value={address}
            onChange={(event) => setAddress(event.target.value)}
          />
          <Button type="submit" isBusy={addPage.isPending}>
            <Globe className="size-4" aria-hidden /> Add page
          </Button>
        </form>
        <input
          ref={file}
          type="file"
          multiple
          hidden
          accept=".md,.txt,.html,.htm,.pdf,.docx"
          onChange={(event) => {
            upload.mutate([...(event.target.files ?? [])]);
            event.target.value = "";
          }}
        />
        <Button look="main" isBusy={upload.isPending} onClick={() => file.current?.click()}>
          <Upload className="size-4" aria-hidden /> Add files
        </Button>
      </div>
      {view.sources.length === 0 ? (
        <Empty title="No sources yet">Markdown, text, HTML, PDF and Word files work.</Empty>
      ) : (
        <Card>
          <ul className="divide-y divide-line">
            {view.sources.map((source) => (
              <li key={source.sourceId} className="flex items-center gap-3 px-4 py-2.5">
                <span className="min-w-0 flex-1">
                  <span className="block truncate">{source.title}</span>
                  {source.problem && <span className="block text-xs text-bad">{source.problem}</span>}
                </span>
                {source.readers.length > 0 && (
                  <span className="text-xs text-muted">Only {source.readers.join(", ")}</span>
                )}
                <span className="text-xs text-muted">
                  {source.loadedAt ? ago(source.loadedAt) : "Waiting"}
                </span>
                <Button
                  small
                  look="quiet"
                  aria-label={`Remove ${source.title}`}
                  onClick={() => remove.mutate(source.sourceId)}
                >
                  <Trash2 className="size-4" />
                </Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
    </section>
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
