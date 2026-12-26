"use client";

import { Select } from "@/components/ui/form";
import { api } from "@/lib/api";
import type { CollectionView } from "@/lib/types";
import { useChange } from "@/lib/use-api";

/** How often the collection is loaded again without anybody asking. */
export function LoadPlan({ view }: { view: CollectionView }) {
  const path = `collections/${view.collection.collectionId}/plan`;
  const change = useChange((days: number | null) => api.put("knowledge", path, { days }), {
    done: "Saved",
    refresh: ["knowledge"],
  });
  return (
    <Select
      aria-label="Load by itself"
      className="w-auto"
      disabled={change.isPending}
      value={view.plan?.days ?? ""}
      onChange={(event) => change.mutate(event.target.value ? Number(event.target.value) : null)}
    >
      <option value="">Load only when asked</option>
      <option value="1">Load every day</option>
      <option value="7">Load every week</option>
      <option value="30">Load every 30 days</option>
    </Select>
  );
}
