import { useState } from "react";
import { FileSpreadsheet, FileText, Sparkles, type LucideIcon } from "lucide-react";
import { TableCases } from "./table-cases";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Select } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { Collection, SavedTestCase } from "@/lib/types";
import { useChange, useRead } from "@/lib/use-api";

type Way = "design" | "documents" | "table";
const WAYS: { way: Way; icon: LucideIcon; title: string; text: string }[] = [
  { way: "design", icon: Sparkles, title: "From the design", text: "A model thinks up cases for this agent" },
  { way: "documents", icon: FileText, title: "From documents", text: "Questions that your documents answer" },
  { way: "table", icon: FileSpreadsheet, title: "From a table", text: "Your own questions and good answers" },
];

interface Props {
  agentId: string;
  isOpen: boolean;
  onClose: () => void;
}

/** Many test cases at once. All three ways end in the same list. */
export function MoreCases({ agentId, isOpen, onClose }: Props) {
  const [way, setWay] = useState<Way>("design");
  return (
    <Dialog title="Add many test cases" isOpen={isOpen} onClose={onClose}>
      <div className="mb-4 grid gap-2 sm:grid-cols-3" role="group" aria-label="Where do they come from?">
        {WAYS.map(({ way: one, icon: Icon, title, text }) => (
          <button
            key={one}
            type="button"
            aria-pressed={way === one}
            onClick={() => setWay(one)}
            className={cn(
              "cursor-pointer rounded-lg border border-line p-3 text-left hover:bg-sunken",
              way === one && "border-accent bg-accent-soft",
            )}
          >
            <Icon className="mb-1.5 size-5 text-accent" aria-hidden />
            <span className="block font-medium">{title}</span>
            <span className="text-xs text-muted">{text}</span>
          </button>
        ))}
      </div>
      {way === "table" ? (
        <TableCases agentId={agentId} onDone={onClose} />
      ) : (
        <Drafts key={way} agentId={agentId} fromDocuments={way === "documents"} onDone={onClose} />
      )}
    </Dialog>
  );
}

interface DraftsProps {
  agentId: string;
  fromDocuments: boolean;
  onDone: () => void;
}

function Drafts({ agentId, fromDocuments, onDone }: DraftsProps) {
  const collections = useRead<Collection[]>("knowledge", "collections", { when: fromDocuments }).data ?? [];
  const filled = collections.filter((collection) => collection.passages > 0);
  const [chosen, setChosen] = useState<string>();
  const collection = fromDocuments ? (chosen ?? filled[0]?.name) : null;
  const draft = useChange(
    () => api.post<SavedTestCase[]>("studio", `agents/${agentId}/test-cases/draft`, { collection }),
    { done: "The drafts are ready. Check each one before it counts", refresh: ["studio"], then: onDone },
  );
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        draft.mutate(undefined);
      }}
    >
      {fromDocuments && (
        <Field
          label="Documents"
          hint="Some passages are picked by chance, so a second round brings new questions."
        >
          <Select value={collection ?? ""} onChange={(event) => setChosen(event.target.value)}>
            {filled.map((one) => (
              <option key={one.collectionId} value={one.name}>
                {one.name}
              </option>
            ))}
          </Select>
        </Field>
      )}
      <Note>You check each case, and only then it counts.</Note>
      <div className="flex justify-end">
        <Button look="main" type="submit" isBusy={draft.isPending} disabled={collection === undefined}>
          Write the cases
        </Button>
      </div>
    </form>
  );
}
