import { Checkbox, Field, Input, Textarea } from "@/components/ui/form";
import type { SimulatedPerson } from "@/lib/types";

const FIRST: SimulatedPerson = { who: "", goal: "", mostMessages: 5 };

interface Props {
  person: SimulatedPerson | null;
  onChange: (person: SimulatedPerson | null) => void;
}

/** Turns one task into a whole talk, in which a model plays the person. */
export function TalkFields({ person, onChange }: Props) {
  return (
    <div className="space-y-3 rounded-lg border border-line p-3">
      <Checkbox
        label="Test a whole talk: a model plays the person and writes more messages"
        checked={person !== null}
        onChange={(event) => onChange(event.target.checked ? FIRST : null)}
      />
      {person && (
        <>
          <Field label="Who is this person?">
            <Input
              required
              maxLength={1000}
              placeholder="A new colleague in a hurry who does not know our words"
              value={person.who}
              onChange={(event) => onChange({ ...person, who: event.target.value })}
            />
          </Field>
          <Field
            label="What do they want to have at the end?"
            hint="Without a rule for the AI judge below, the talk went well if they got this."
          >
            <Textarea
              required
              className="min-h-16"
              maxLength={1000}
              placeholder="Know how many days of leave they get, and how to ask for them"
              value={person.goal}
              onChange={(event) => onChange({ ...person, goal: event.target.value })}
            />
          </Field>
          <Field label="Most messages that they write" hint="Each message is one more run of the agent.">
            <Input
              required
              type="number"
              className="w-24"
              min={2}
              max={10}
              value={person.mostMessages}
              onChange={(event) => onChange({ ...person, mostMessages: event.target.valueAsNumber || 2 })}
            />
          </Field>
        </>
      )}
    </div>
  );
}
