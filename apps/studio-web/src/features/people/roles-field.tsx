import { ROLES } from "./types";

interface Props {
  roles: string[];
  onChange: (roles: string[]) => void;
}

export function RolesField({ roles, onChange }: Props) {
  return (
    <fieldset className="space-y-2">
      <legend className="mb-1.5 text-xs font-medium text-muted">What this person may do</legend>
      {ROLES.map(({ name, title, text }) => (
        <label key={name} className="flex cursor-pointer gap-2.5">
          <input
            type="checkbox"
            className="mt-0.5 size-4 accent-accent"
            checked={roles.includes(name)}
            onChange={(event) =>
              onChange(event.target.checked ? [...roles, name] : roles.filter((role) => role !== name))
            }
          />
          <span>
            {title}
            <span className="block text-xs text-muted">{text}</span>
          </span>
        </label>
      ))}
      <p className="text-xs text-muted">Without any of these, a person can talk with live agents.</p>
    </fieldset>
  );
}
