import { useState } from "react";
import { casesIn, MOST_CASES, readTable } from "./old-cases";
import type { Trial } from "./types";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

interface Props {
  agentId: string;
  isOpen: boolean;
  onClose: () => void;
  onStarted: (trial: Trial) => void;
}

export function NewTrial({ agentId, isOpen, onClose, onStarted }: Props) {
  const [name, setName] = useState("");
  const [text, setText] = useState("");
  const [columns, setColumns] = useState<{ input?: number; people?: number }>({});
  const table = readTable(text);
  const titles = table[0] ?? [];
  const input = columns.input ?? 0;
  const people = columns.people ?? Math.max(titles.length - 1, 0);
  const cases = casesIn(table, input, people);
  const start = useChange(
    () => api.post<Trial>("runtime", `agents/${agentId}/trials`, { name, cases: cases.slice(0, MOST_CASES) }),
    { done: "The trial has started", refresh: ["runtime"], then: onStarted },
  );
  return (
    <Dialog
      title="New trial"
      text="The agent reads your real apps for each old case, but it changes nothing in them."
      isOpen={isOpen}
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          start.mutate(undefined);
        }}
      >
        <Field label="Name">
          <Input
            required
            maxLength={120}
            placeholder="Invoices of March"
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        </Field>
        <Field label="A CSV file with old cases">
          <input
            type="file"
            accept=".csv,.tsv,.txt,text/csv"
            className="block text-sm"
            onChange={async (event) => setText((await event.target.files?.[0]?.text()) ?? "")}
          />
        </Field>
        <Field
          label="Or paste the rows from a spreadsheet"
          hint="The first row has the titles. One column says what came in, another one what people did."
        >
          <Textarea
            className="min-h-28 font-mono text-xs"
            placeholder={"case,what people did\nCheck invoice INV-1001,Paid it"}
            value={text}
            onChange={(event) => setText(event.target.value)}
          />
        </Field>
        {titles.length > 1 && (
          <div className="grid gap-4 sm:grid-cols-2">
            <ColumnChoice
              label="What came in"
              titles={titles}
              value={input}
              onChange={(value) => setColumns({ ...columns, input: value })}
            />
            <ColumnChoice
              label="What people did"
              titles={titles}
              value={people}
              onChange={(value) => setColumns({ ...columns, people: value })}
            />
          </div>
        )}
        {text && <Found rows={table.length - 1} cases={cases.length} isOneColumn={input === people} />}
        <div className="flex justify-end">
          <Button
            look="main"
            type="submit"
            isBusy={start.isPending}
            disabled={cases.length === 0 || input === people}
          >
            Start
          </Button>
        </div>
      </form>
    </Dialog>
  );
}

function ColumnChoice(props: {
  label: string;
  titles: string[];
  value: number;
  onChange: (value: number) => void;
}) {
  return (
    <Field label={props.label}>
      <Select value={props.value} onChange={(event) => props.onChange(Number(event.target.value))}>
        {props.titles.map((title, index) => (
          <option key={index} value={index}>
            {title || `Column ${index + 1}`}
          </option>
        ))}
      </Select>
    </Field>
  );
}

function Found({ rows, cases, isOneColumn }: { rows: number; cases: number; isOneColumn: boolean }) {
  if (isOneColumn) return <Note tone="warn">Two different columns are needed.</Note>;
  if (cases === 0) return <Note tone="warn">No row has both texts yet.</Note>;
  const used = Math.min(cases, MOST_CASES);
  const left = rows - used;
  return (
    <Note>
      {used === 1 ? "1 case is" : `${used} cases are`} ready.
      {left > 0 &&
        ` ${left} rows are left out, because a text is missing or a trial takes at most ${MOST_CASES}.`}
    </Note>
  );
}
