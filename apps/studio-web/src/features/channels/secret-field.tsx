import { Field, Input } from "@/components/ui/form";

interface Props {
  label: string;
  hint?: string;
  value: string;
  onChange: (value: string) => void;
}

export function SecretField({ label, hint, value, onChange }: Props) {
  return (
    <Field label={label} hint={hint}>
      <Input
        required
        type="password"
        autoComplete="off"
        value={value}
        onChange={(event) => onChange(event.target.value.trim())}
      />
    </Field>
  );
}
