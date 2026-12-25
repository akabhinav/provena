import { useState } from "react";
import { rowsWith } from "./table-rows";
import { readTable } from "@/features/trials/old-cases";
import { Button } from "@/components/ui/button";
import { Field, Select, Textarea } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { SavedTestCase } from "@/lib/types";
import { useChange } from "@/lib/use-api";

/** Questions with good answers, from a CSV file or copied from a spreadsheet. */
export function TableCases({ agentId, onDone }: { agentId: string; onDone: () => void }) {
  const [text, setText] = useState("");
  const [columns, setColumns] = useState<{ input?: number; answer?: number }>({});
  const table = readTable(text);
  const titles = table[0] ?? [];
  const input = columns.input ?? 0;
  const answer = columns.answer ?? 1;
  const { rows, left } = rowsWith(table, input, answer);
  const add = useChange(
    () => api.post<SavedTestCase[]>("studio", `agents/${agentId}/test-cases/import`, { rows }),
    { done: "The cases count from the next test on", refresh: ["studio"], then: onDone },
  );
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        add.mutate(undefined);
      }}
    >
      <Field label="A CSV file with questions and good answers">
        <input
          type="file"
          accept=".csv,.tsv,.txt,text/csv"
          className="block text-sm"
          onChange={async (event) => setText((await event.target.files?.[0]?.text()) ?? "")}
        />
      </Field>
      <Field label="Or paste the rows from a spreadsheet" hint="The first row has the titles.">
        <Textarea
          className="min-h-28 font-mono text-xs"
          placeholder={"question,good answer\nHow many days of leave do I get?,24 days each year"}
          value={text}
          onChange={(event) => setText(event.target.value)}
        />
      </Field>
      {titles.length > 1 && (
        <div className="grid gap-4 sm:grid-cols-2">
          <Column
            label="What people ask"
            titles={titles}
            value={input}
            onChange={(value) => setColumns({ ...columns, input: value })}
          />
          <Column
            label="A good answer"
            titles={titles}
            value={answer}
            onChange={(value) => setColumns({ ...columns, answer: value })}
          />
        </div>
      )}
      {text && (
        <Note tone={rows.length ? "plain" : "warn"}>
          {rows.length} {rows.length === 1 ? "case is" : "cases are"} ready.
          {left > 0 && ` ${left} rows are left out, because a text is missing or too long.`} The AI judge
          compares the facts and not the words.
        </Note>
      )}
      <div className="flex justify-end">
        <Button look="main" type="submit" isBusy={add.isPending} disabled={rows.length === 0}>
          Add the cases
        </Button>
      </div>
    </form>
  );
}

interface ColumnProps {
  label: string;
  titles: string[];
  value: number;
  onChange: (value: number) => void;
}

function Column({ label, titles, value, onChange }: ColumnProps) {
  return (
    <Field label={label}>
      <Select value={value} onChange={(event) => onChange(Number(event.target.value))}>
        {titles.map((title, index) => (
          <option key={index} value={index}>
            {title || `Column ${index + 1}`}
          </option>
        ))}
      </Select>
    </Field>
  );
}
