import { useState } from "react";
import { FlaskConical } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { AgentView } from "@/lib/types";
import { useChange } from "@/lib/use-api";

/** Freezes the draft as a new version and runs its tests. */
export function TestDraft({ view }: { view: AgentView }) {
  const [note, setNote] = useState("");
  const create = useChange(
    () =>
      api.post("studio", `agents/${view.agentId}/versions`, { revision: view.revision, note: note.trim() }),
    { done: "The tests are running", refresh: ["studio"], then: () => setNote("") },
  );
  if (view.problems.length > 0) {
    return (
      <Note tone="warn">
        The design has {view.problems.length} open problems. Fix them on the Design page first.
      </Note>
    );
  }
  return (
    <form
      className="flex flex-wrap items-end gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        create.mutate(undefined);
      }}
    >
      <div className="min-w-60 flex-1">
        <Field label="What changed in this version">
          <Input
            required
            value={note}
            maxLength={500}
            placeholder="It asks a person above 10,000"
            onChange={(event) => setNote(event.target.value)}
          />
        </Field>
      </div>
      <Button look="main" type="submit" isBusy={create.isPending} disabled={!note.trim()}>
        <FlaskConical className="size-4" aria-hidden /> Test the draft
      </Button>
    </form>
  );
}
