"use client";

import { useState } from "react";
import { AppNameFields, useAppName } from "./app-name-fields";
import type { KnownApp, OwnRegistration } from "./known-apps";
import { useSignIn } from "./use-connect";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/form";
import { Code, Note } from "@/components/ui/parts";

interface Props {
  app: KnownApp;
  signIn: "at once" | OwnRegistration;
  onBack: () => void;
}

/** The admin leaves for the page of the app, says yes there, and comes back. */
export function ConnectWithSignIn({ app, signIn, onBack }: Props) {
  const [place, setPlace] = useAppName(app);
  const [client, setClient] = useState({ id: "", secret: "", directory: "" });
  const leave = useSignIn();
  const own = signIn === "at once" ? undefined : signIn;
  const inDirectory = (address: string) =>
    address.replace("{directory}", encodeURIComponent(client.directory));
  const registration = own && {
    clientId: client.id,
    clientSecret: client.secret,
    signInUrl: inDirectory(own.signInUrl),
    tokenUrl: inDirectory(own.tokenUrl),
    scope: own.scope,
  };
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        leave.mutate({
          ...place,
          kind: app.openApi ? "REST" : "MCP",
          openApi: app.openApi ? JSON.stringify(app.openApi) : null,
          registration: registration ?? null,
        });
      }}
    >
      <Note>
        The page of {app.title} opens. Agents then work with the rights of the account that you use there, so
        a separate account with few rights is best.{" "}
        <a href={app.guide} target="_blank" rel="noreferrer" className="font-medium underline">
          Guide of {app.title}
        </a>
      </Note>
      {own && <Steps own={own} title={app.title} />}
      {own && (
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Client ID">
            <Input
              required
              autoComplete="off"
              value={client.id}
              onChange={(event) => setClient({ ...client, id: event.target.value.trim() })}
            />
          </Field>
          <Field label="Client secret">
            <Input
              required
              type="password"
              autoComplete="off"
              value={client.secret}
              onChange={(event) => setClient({ ...client, secret: event.target.value.trim() })}
            />
          </Field>
          {own.signInUrl.includes("{directory}") && (
            <Field label="Directory (tenant) ID">
              <Input
                required
                value={client.directory}
                onChange={(event) => setClient({ ...client, directory: event.target.value.trim() })}
              />
            </Field>
          )}
        </div>
      )}
      <AppNameFields app={app} value={place} onChange={setPlace} />
      <div className="flex justify-between gap-2">
        <Button look="quiet" onClick={onBack}>
          Back
        </Button>
        <Button look="main" type="submit" isBusy={leave.isPending}>
          Sign in to {app.title}
        </Button>
      </div>
    </form>
  );
}

function Steps({ own, title }: { own: OwnRegistration; title: string }) {
  return (
    <div className="space-y-3 text-sm">
      <p>
        {title} must know Provena first. You do this once, at{" "}
        <a href={own.page} target="_blank" rel="noreferrer" className="font-medium underline">
          {new URL(own.page).host}
        </a>
        .
      </p>
      <ol className="list-decimal space-y-1 pl-5">
        {own.steps.map((step) => (
          <li key={step}>{step}</li>
        ))}
      </ol>
      <ReturnAddress />
      <p className="text-xs text-muted">Rights that Provena asks for</p>
      <Code>{own.scope.split(" ").join("\n")}</Code>
    </div>
  );
}

export function ReturnAddress() {
  return (
    <>
      <p className="text-xs text-muted">Address that the app sends you back to</p>
      <Code>{`${window.location.origin}/tools/signed-in`}</Code>
    </>
  );
}
