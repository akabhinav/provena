"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { Badge, Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Collection, CollectionView } from "@/lib/types";
import { useChange, useRead } from "@/lib/use-api";

export default function KnowledgePage() {
  const collections = useRead<Collection[]>("knowledge", "collections", { every: 5_000 });
  const [isNew, setNew] = useState(false);
  return (
    <div className="mx-auto max-w-4xl p-6 lg:p-8">
      <PageHead
        title="Knowledge"
        text="Documents that agents may search. Each person finds only what they may read."
      >
        <Button look="main" onClick={() => setNew(true)}>
          <Plus className="size-4" aria-hidden /> New collection
        </Button>
      </PageHead>
      {!collections.data && <Loading error={collections.error} />}
      {collections.data?.length === 0 && (
        <Empty title="No documents yet">Make a collection, then add files or web pages.</Empty>
      )}
      {!!collections.data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {collections.data.map((collection) => (
              <li key={collection.collectionId}>
                <Link
                  href={`/knowledge/${collection.collectionId}`}
                  className="flex items-center gap-4 px-4 py-3 hover:bg-sunken"
                >
                  <span className="min-w-0 flex-1">
                    <span className="block font-medium">{collection.name}</span>
                    <span className="block truncate text-xs text-muted">{collection.description}</span>
                  </span>
                  {collection.isLoading && <Badge tone="accent">Loading</Badge>}
                  <span className="text-xs text-muted">
                    {collection.readers.length ? collection.readers.join(", ") : "Everybody"}
                  </span>
                  <span className="w-24 text-right text-xs text-muted">{collection.sources} sources</span>
                </Link>
              </li>
            ))}
          </ul>
        </Card>
      )}
      <NewCollection isOpen={isNew} onClose={() => setNew(false)} />
    </div>
  );
}

function NewCollection({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }) {
  const router = useRouter();
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [readers, setReaders] = useState("");
  const create = useChange(
    () =>
      api.post<CollectionView>("knowledge", "collections", {
        name,
        description,
        readers: readers.split(/[\s,]+/).filter(Boolean),
      }),
    { refresh: ["knowledge"], then: (view) => router.push(`/knowledge/${view.collection.collectionId}`) },
  );
  return (
    <Dialog title="New collection" isOpen={isOpen} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          create.mutate(undefined);
        }}
      >
        <Field label="Short name" hint="Small letters, digits and dashes. Agents use this name.">
          <Input
            required
            autoFocus
            pattern="[a-z][a-z0-9\-]+"
            value={name}
            placeholder="policies"
            onChange={(event) => setName(event.target.value)}
          />
        </Field>
        <Field label="What is in it">
          <Input value={description} onChange={(event) => setDescription(event.target.value)} />
        </Field>
        <Field label="Roles that may read it" hint="Leave it empty for everybody in the company.">
          <Input
            value={readers}
            placeholder="hr, manager"
            onChange={(event) => setReaders(event.target.value)}
          />
        </Field>
        <div className="flex justify-end">
          <Button look="main" type="submit" isBusy={create.isPending}>
            Create
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
