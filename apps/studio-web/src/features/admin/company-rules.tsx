"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/form";
import { Loading, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { CompanyRules } from "@/lib/company";
import { useChange, useRead } from "@/lib/use-api";

const SHOWN = 5;

/** Said once here, so that nobody has to write it into each agent. */
export function CompanyRulesForm() {
  const saved = useRead<CompanyRules>("studio", "company/rules");
  const [text, setText] = useState<string>();
  const save = useChange(
    (value: string) => api.put<CompanyRules>("studio", "company/rules", { text: value }),
    {
      done: "New versions follow these rules",
      refresh: ["studio"],
      // The person may have typed on while we were saving. Then their newer text stays.
      then: (now) => setText((typed) => (typed?.trim() === now.text ? undefined : typed)),
    },
  );
  const rules = saved.data;
  if (!rules) return <Loading error={saved.error} />;
  const shown = text ?? rules.text;
  const more = rules.behind.length - SHOWN;
  return (
    <section>
      <h2 className="mb-1 text-base font-semibold">Rules for every agent</h2>
      <p className="mb-3 text-muted">
        Each agent reads them after its own instructions, and they win over those. Write what is true for the
        whole company. Limits and approvals are set for each tool, and not here.
      </p>
      <form
        className="space-y-3"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate(shown);
        }}
      >
        <Textarea
          aria-label="Rules for every agent"
          className="min-h-32"
          maxLength={4000}
          value={shown}
          placeholder={"Write in simple English.\nNever promise a date that is not in our records."}
          onChange={(event) => setText(event.target.value)}
        />
        <Button type="submit" isBusy={save.isPending} disabled={shown === rules.text}>
          Save
        </Button>
      </form>
      {rules.behind.length > 0 && (
        <div className="mt-3">
          <Note tone="warn">
            Still at work with other rules: {rules.behind.slice(0, SHOWN).join(", ")}
            {more > 0 && ` and ${more} more`}. Test and publish them again, and they follow the new ones.
          </Note>
        </div>
      )}
    </section>
  );
}
