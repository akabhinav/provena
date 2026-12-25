import { Field, Input } from "@/components/ui/form";

interface Props {
  from: string;
  to: string;
  onChange: (days: { from: string; to: string }) => void;
}

export function Days({ from, to, onChange }: Props) {
  return (
    <>
      <Field label="From">
        <Input
          type="date"
          value={from}
          max={to}
          onChange={(event) => event.target.value && onChange({ from: event.target.value, to })}
        />
      </Field>
      <Field label="To">
        <Input
          type="date"
          value={to}
          min={from}
          onChange={(event) => event.target.value && onChange({ from, to: event.target.value })}
        />
      </Field>
    </>
  );
}
