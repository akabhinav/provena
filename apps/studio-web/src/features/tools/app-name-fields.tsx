import { useState } from "react";
import type { KnownApp } from "./known-apps";
import { Field, Input, Select } from "@/components/ui/form";

export interface AppName {
  name: string;
  address: string;
}

export function useAppName(app: KnownApp) {
  return useState<AppName>({ name: app.name, address: app.addresses[0]!.address });
}

interface Props {
  app: KnownApp;
  value: AppName;
  onChange: (value: AppName) => void;
}

export function AppNameFields({ app, value, onChange }: Props) {
  return (
    <>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label="Short name" hint="Agents see the tools under this name">
          <Input
            required
            pattern="[a-z][a-z0-9_]+"
            value={value.name}
            onChange={(event) => onChange({ ...value, name: event.target.value })}
          />
        </Field>
        {app.addresses.length > 1 && (
          <Field label="Which one">
            <Select
              value={value.address}
              onChange={(event) => onChange({ ...value, address: event.target.value })}
            >
              {app.addresses.map((choice) => (
                <option key={choice.address} value={choice.address}>
                  {choice.title}
                </option>
              ))}
            </Select>
          </Field>
        )}
      </div>
      <p className="text-xs text-muted">
        Provena talks only to {new URL(value.address).host}. Set the danger and the approvals of each tool
        before an agent uses it.
      </p>
    </>
  );
}
