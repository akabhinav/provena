"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Field, Select } from "@/components/ui/form";
import { Loading, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange, useRead } from "@/lib/use-api";

interface Keeping {
  keepDays: number | null;
}
const CHOICES = [30, 90, 180, 365, 730, 1825];
const wordsFor = (days: number) => {
  if (days % 365) return `${days} days`;
  return days === 365 ? "1 year" : `${days / 365} years`;
};

/** Deleting cannot be undone, so the page says what goes before the person saves. */
export function KeepDays() {
  const saved = useRead<Keeping>("runtime", "privacy/keeping");
  const [chosen, setChosen] = useState<string>();
  const save = useChange((keepDays: number | null) => api.put("runtime", "privacy/keeping", { keepDays }), {
    done: "Saved",
    refresh: ["runtime"],
    then: () => setChosen(undefined),
  });
  if (!saved.data) return <Loading error={saved.error} />;
  const { keepDays } = saved.data;
  const shown = chosen ?? String(keepDays ?? "");
  const isLess = !!shown && Number(shown) < (keepDays ?? Infinity);
  return (
    <section>
      <h2 className="mb-1 text-base font-semibold">How long runs are kept</h2>
      <p className="mb-3 max-w-prose text-muted">
        A run holds what a person asked, what the agent read and what it answered. Older runs are deleted with
        their thumbs, reviews and approvals. What an agent remembers has its own end, and the log of who did
        what stays for auditors.
      </p>
      <form
        className="flex flex-wrap items-end gap-3"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate(shown ? Number(shown) : null);
        }}
      >
        <Field label="Keep runs">
          <Select value={shown} onChange={(event) => setChosen(event.target.value)}>
            <option value="">For ever</option>
            {[...new Set([...CHOICES, ...(keepDays ? [keepDays] : [])])]
              .sort((one, other) => one - other)
              .map((days) => (
                <option key={days} value={days}>
                  {wordsFor(days)}
                </option>
              ))}
          </Select>
        </Field>
        <Button
          type="submit"
          look={isLess ? "danger" : "plain"}
          isBusy={save.isPending}
          disabled={shown === String(keepDays ?? "")}
        >
          {isLess ? "Save and delete older runs" : "Save"}
        </Button>
      </form>
      {isLess && (
        <div className="mt-3 max-w-prose">
          <Note tone="warn">
            Runs older than {wordsFor(Number(shown))} are deleted within the next hours. This cannot be
            undone.
          </Note>
        </div>
      )}
    </section>
  );
}
