"use client";

import { useState } from "react";
import { LoginFields, type Login } from "./login-fields";
import { useConnect, useSignIn, type Connection } from "./use-connect";
import { Button } from "@/components/ui/button";
import { Field, Input, Select, Textarea } from "@/components/ui/form";

const KINDS = {
  REST: "Web API with an OpenAPI file",
  MCP: "MCP server",
  A2A: "Agent of another platform (A2A)",
  SANDBOX: "Sandbox for code and web pages",
};
/** For an app that is not in the list, such as one of your own. */
export function ConnectOtherApp({ onBack, onDone }: { onBack: () => void; onDone: () => void }) {
  const [form, setForm] = useState({
    name: "",
    kind: "REST" as Connection["kind"],
    address: "",
    secret: "",
    openApi: "",
  });
  const [login, setLogin] = useState<Login>({
    method: "API_KEY",
    header: "x-api-key",
    tokenUrl: "",
    clientId: "",
    signInUrl: "",
    scope: "",
  });
  const isSandbox = form.kind === "SANDBOX";
  const connect = useConnect(onDone);
  const leave = useSignIn();
  const text = (name: keyof typeof form) => ({
    value: form[name],
    onChange: (event: { target: { value: string } }) => setForm({ ...form, [name]: event.target.value }),
  });
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault();
        const app = {
          name: form.name,
          kind: form.kind,
          address: form.address,
          openApi: form.openApi || null,
        };
        if (login.method === "SIGN_IN" && !isSandbox) {
          leave.mutate({ ...app, registration: registrationOf(login, form.secret) });
          return;
        }
        connect.mutate({
          ...app,
          login: isSandbox ? { method: "NONE" } : login,
          secret: form.secret || null,
        });
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label="Kind">
          <Select {...text("kind")}>
            {Object.entries(KINDS).map(([key, title]) => (
              <option key={key} value={key}>
                {title}
              </option>
            ))}
          </Select>
        </Field>
        <Field label="Short name">
          <Input required pattern="[a-z][a-z0-9_]+" placeholder="finance" {...text("name")} />
        </Field>
      </div>
      {!isSandbox && (
        <>
          <Field label="Address">
            <Input required type="url" placeholder="https://api.example.com" {...text("address")} />
          </Field>
          <LoginFields
            login={login}
            onLogin={setLogin}
            secret={form.secret}
            onSecret={(secret) => setForm({ ...form, secret })}
            isMcp={form.kind === "MCP"}
          />
        </>
      )}
      {form.kind === "REST" && (
        <Field label="OpenAPI file" hint="Paste the JSON here. Each operation becomes a tool.">
          <Textarea required className="min-h-32 font-mono text-xs" {...text("openApi")} />
        </Field>
      )}
      <div className="flex justify-between gap-2">
        <Button look="quiet" onClick={onBack}>
          Back
        </Button>
        <Button look="main" type="submit" isBusy={connect.isPending || leave.isPending}>
          Connect
        </Button>
      </div>
    </form>
  );
}

/** An MCP server that lets Provena introduce itself needs no client ID. */
function registrationOf(login: Login, secret: string) {
  if (!login.clientId) return null;
  return {
    clientId: login.clientId,
    clientSecret: secret || null,
    signInUrl: login.signInUrl || null,
    tokenUrl: login.tokenUrl || null,
    scope: login.scope || null,
  };
}
