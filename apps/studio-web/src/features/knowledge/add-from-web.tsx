"use client";

import { useState } from "react";
import { Globe } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input, Select } from "@/components/ui/form";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

/** One page, or everything below an address. */
export function AddFromWeb({ path }: { path: string }) {
  const [isOpen, setOpen] = useState(false);
  const [address, setAddress] = useState("");
  const [isWhole, setWhole] = useState(true);
  const [mostPages, setMostPages] = useState(100);
  const add = useChange(
    () =>
      isWhole
        ? api.post("knowledge", `${path}/websites`, { address, mostPages })
        : api.post("knowledge", `${path}/pages`, { address }),
    {
      done: isWhole ? "Provena reads the website now" : "The page is loading",
      refresh: ["knowledge"],
      then: () => {
        setAddress("");
        setOpen(false);
      },
    },
  );
  return (
    <>
      <Button onClick={() => setOpen(true)}>
        <Globe className="size-4" aria-hidden /> Add from the web
      </Button>
      <Dialog title="Add from the web" isOpen={isOpen} onClose={() => setOpen(false)}>
        <form
          className="space-y-4"
          onSubmit={(event) => {
            event.preventDefault();
            add.mutate(undefined);
          }}
        >
          <Field label="Address">
            <Input
              type="url"
              required
              autoFocus
              placeholder="https://www.example.com/help"
              value={address}
              onChange={(event) => setAddress(event.target.value)}
            />
          </Field>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="What to read">
              <Select
                value={isWhole ? "all" : "one"}
                onChange={(event) => setWhole(event.target.value === "all")}
              >
                <option value="all">The website below this address</option>
                <option value="one">Only this page</option>
              </Select>
            </Field>
            {isWhole && (
              <Field label="Most pages" hint="Up to 1,000. The pages near the start come first">
                <Input
                  type="number"
                  required
                  min={1}
                  max={1000}
                  value={mostPages}
                  onChange={(event) => setMostPages(event.target.valueAsNumber || 1)}
                />
              </Field>
            )}
          </div>
          <p className="text-xs text-muted">
            {isWhole
              ? "Provena follows links and the sitemap, stays below the address, and keeps to what the website allows in its robots.txt. Pages behind a login are not read."
              : "Provena reads the text of this page and follows no links."}
          </p>
          <div className="flex justify-end">
            <Button look="main" type="submit" isBusy={add.isPending}>
              Add
            </Button>
          </div>
        </form>
      </Dialog>
    </>
  );
}
