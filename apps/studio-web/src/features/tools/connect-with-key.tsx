"use client";

import { useState } from "react";
import { AppNameFields, useAppName } from "./app-name-fields";
import type { KnownApp } from "./known-apps";
import { useConnect } from "./use-connect";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/form";
import { Note } from "@/components/ui/parts";

interface Props {
  app: KnownApp;
  appKey: { title: string; howTo: string };
  onBack: () => void;
  onDone: () => void;
}

/** Only the key is missing. All the rest is known. */
export function ConnectWithKey({ app, appKey, onBack, onDone }: Props) {
  const [place, setPlace] = useAppName(app);
  const [secret, setSecret] = useState("");
  const connect = useConnect(onDone);
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        connect.mutate({ ...place, kind: "MCP", login: { method: "BEARER" }, secret, openApi: null });
      }}
    >
      <Note>
        {appKey.howTo}{" "}
        <a href={app.guide} target="_blank" rel="noreferrer" className="font-medium underline">
          Guide of {app.title}
        </a>
      </Note>
      <Field label={appKey.title}>
        <Input
          required
          autoFocus
          type="password"
          autoComplete="off"
          value={secret}
          onChange={(event) => setSecret(event.target.value.trim())}
        />
      </Field>
      <AppNameFields app={app} value={place} onChange={setPlace} />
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
