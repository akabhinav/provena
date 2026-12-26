"use client";

import { useState } from "react";
import type { KnownApp } from "./known-apps";
import { useConnect } from "./use-connect";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";

interface Props {
  app: KnownApp;
  onBack: () => void;
  onDone: () => void;
}

/** Only the key is missing. All the rest is known. */
export function ConnectKnownApp({ app, onBack, onDone }: Props) {
  const [name, setName] = useState(app.name);
  const [secret, setSecret] = useState("");
  const [address, setAddress] = useState(app.addresses[0]!.address);
  const connect = useConnect(onDone);
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        connect.mutate({ name, kind: "MCP", address, login: { method: "BEARER" }, secret, openApi: null });
      }}
    >
      <Note>
        {app.howTo}{" "}
        <a href={app.guide} target="_blank" rel="noreferrer" className="font-medium underline">
          Guide of {app.title}
        </a>
      </Note>
      <Field label={app.key}>
        <Input
          required
          autoFocus
          type="password"
          autoComplete="off"
          value={secret}
          onChange={(event) => setSecret(event.target.value.trim())}
        />
      </Field>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label="Short name" hint="Agents see the tools under this name">
          <Input
            required
            pattern="[a-z][a-z0-9_]+"
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        </Field>
        {app.addresses.length > 1 && (
          <Field label="Which one">
            <Select value={address} onChange={(event) => setAddress(event.target.value)}>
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
        Provena talks only to {new URL(address).host}. Each tool starts as one that changes something, so set
        its danger and approvals before an agent uses it.
      </p>
      <div className="flex justify-between gap-2">
        <Button look="quiet" onClick={onBack}>
          Back
        </Button>
        <Button look="main" type="submit" isBusy={connect.isPending}>
          Connect {app.title}
        </Button>
      </div>
    </form>
  );
}
