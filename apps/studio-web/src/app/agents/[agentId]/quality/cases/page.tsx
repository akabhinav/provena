"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { Plus, Sparkles, Trash2 } from "lucide-react";
import { CaseForm } from "@/features/testing/case-form";
import { MoreCases } from "@/features/testing/more-cases";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Badge, Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { SavedTestCase } from "@/lib/types";
import { useChange, useRead } from "@/lib/use-api";

const ORIGINS = {
  PERSON: "Written by a person",
  COPILOT: "Drafted by the copilot",
  RUN: "From a real run",
  TEMPLATE: "From the example",
  DOCUMENT: "Drafted from documents",
  TABLE: "From a table",
};

export default function TestsPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const path = `agents/${agentId}/test-cases`;
  const cases = useRead<SavedTestCase[]>("studio", path);
  const [open, setOpen] = useState<SavedTestCase | "new">();
  const [addsMany, setAddsMany] = useState(false);
  const remove = useChange((caseId: string) => api.delete("studio", `${path}/${caseId}`), {
    refresh: ["studio"],
  });
  return (
    <div>
      <PageHead title="Test cases" text="Only confirmed cases count. Attacks are always tested too.">
        <Button onClick={() => setAddsMany(true)}>
          <Sparkles className="size-4" aria-hidden /> Add many
        </Button>
        <Button look="main" onClick={() => setOpen("new")}>
          <Plus className="size-4" aria-hidden /> New case
        </Button>
      </PageHead>
      {!cases.data && <Loading error={cases.error} />}
      {cases.data?.length === 0 && (
        <Empty title="No test cases yet">Add many at once, or write the first one.</Empty>
      )}
      {!!cases.data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {cases.data.map((item) => (
              <li key={item.content.caseId} className="flex items-center gap-3 px-4 py-3">
                <button className="min-w-0 flex-1 cursor-pointer text-left" onClick={() => setOpen(item)}>
                  <span className="block truncate font-medium hover:underline">{item.content.name}</span>
                  <span className="block truncate text-xs text-muted">{ORIGINS[item.origin]}</span>
                </button>
                {item.content.person && <Badge>Talk</Badge>}
                {item.content.isCritical && <Badge tone="accent">Critical</Badge>}
                {item.isConfirmed ? (
                  <Badge tone="good">Confirmed</Badge>
                ) : (
                  <Badge tone="warn">Check it</Badge>
                )}
                <Button
                  small
                  look="quiet"
                  aria-label={`Remove ${item.content.name}`}
                  onClick={() => remove.mutate(item.content.caseId)}
                >
                  <Trash2 className="size-4" />
                </Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      <MoreCases agentId={agentId} isOpen={addsMany} onClose={() => setAddsMany(false)} />
      <Dialog
        title={open === "new" ? "New test case" : "Test case"}
        isOpen={!!open}
        onClose={() => setOpen(undefined)}
      >
        <CaseForm
          key={open === "new" ? "new" : open?.content.caseId}
          agentId={agentId}
          saved={open === "new" ? undefined : open}
          onDone={() => setOpen(undefined)}
        />
      </Dialog>
    </div>
  );
}
