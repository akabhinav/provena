"use client";

import { useRef, useState } from "react";
import { Trash2, Upload } from "lucide-react";
import { AddFromWeb } from "./add-from-web";
import { Button } from "@/components/ui/button";
import { Card, Empty } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { CollectionView, Website } from "@/lib/types";
import { ago } from "@/lib/words";
import { useChange } from "@/lib/use-api";

type Source = CollectionView["sources"][number];

export function Sources({ view }: { view: CollectionView }) {
  const path = `collections/${view.collection.collectionId}`;
  const file = useRef<HTMLInputElement>(null);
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
  const single = view.sources.filter((source) => !source.websiteId);
  return (
    <section>
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <h2 className="mr-auto text-base font-semibold">Sources</h2>
        <AddFromWeb path={path} />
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
      {single.length + view.websites.length === 0 ? (
        <Empty title="No sources yet">
          Add files (Markdown, text, HTML, PDF or Word), one web page, or a whole website.
        </Empty>
      ) : (
        <Card>
          <ul className="divide-y divide-line">
            {view.websites.map((website) => (
              <WebsiteRow
                key={website.websiteId}
                website={website}
                pages={view.sources.filter((source) => source.websiteId === website.websiteId)}
              />
            ))}
            {single.map((source) => (
              <SourceRow key={source.sourceId} source={source} />
            ))}
          </ul>
        </Card>
      )}
    </section>
  );
}

function WebsiteRow({ website, pages }: { website: Website; pages: Source[] }) {
  const [isOpen, setOpen] = useState(false);
  const remove = useChange(() => api.delete("knowledge", `websites/${website.websiteId}`), {
    done: "The website is gone from every search",
    refresh: ["knowledge"],
  });
  const count = `${website.pages} ${website.pages === 1 ? "page" : "pages"}`;
  return (
    <li>
      <div className="flex items-center gap-3 px-4 py-2.5">
        <button
          type="button"
          aria-expanded={isOpen}
          className="min-w-0 flex-1 cursor-pointer text-left"
          onClick={() => setOpen(!isOpen)}
        >
          <span className="block truncate font-medium">{website.address}</span>
          <span className="block text-xs text-muted">Website, {count}</span>
          {website.problem && <span className="block text-xs text-bad">{website.problem}</span>}
        </button>
        <span className="text-xs text-muted">{website.readAt ? ago(website.readAt) : "Waiting"}</span>
        <Button
          small
          look="quiet"
          aria-label={`Remove ${website.address}`}
          onClick={() =>
            window.confirm(`Remove ${website.address} with ${count}?`) && remove.mutate(undefined)
          }
        >
          <Trash2 className="size-4" />
        </Button>
      </div>
      {isOpen && (
        <ul className="max-h-96 divide-y divide-line overflow-y-auto border-t border-line bg-sunken/50">
          {pages.map((page) => (
            <li key={page.sourceId} className="px-8 py-2 text-sm">
              <a href={page.link} target="_blank" rel="noreferrer" className="hover:underline">
                {page.title}
              </a>
              {page.problem && <span className="block text-xs text-bad">{page.problem}</span>}
            </li>
          ))}
        </ul>
      )}
    </li>
  );
}

function SourceRow({ source }: { source: Source }) {
  const remove = useChange(() => api.delete("knowledge", `sources/${source.sourceId}`), {
    done: "The source is gone from every search",
    refresh: ["knowledge"],
  });
  return (
    <li className="flex items-center gap-3 px-4 py-2.5">
      <span className="min-w-0 flex-1">
        <span className="block truncate">{source.title}</span>
        {source.problem && <span className="block text-xs text-bad">{source.problem}</span>}
      </span>
      {source.readers.length > 0 && (
        <span className="text-xs text-muted">Only {source.readers.join(", ")}</span>
      )}
      <span className="text-xs text-muted">{source.loadedAt ? ago(source.loadedAt) : "Waiting"}</span>
      <Button
        small
        look="quiet"
        aria-label={`Remove ${source.title}`}
        onClick={() => remove.mutate(undefined)}
      >
        <Trash2 className="size-4" />
      </Button>
    </li>
  );
}
