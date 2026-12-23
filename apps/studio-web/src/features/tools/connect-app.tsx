"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input, Select, Textarea } from "@/components/ui/form";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

export interface Connection {
  connectionId: string;
  name: string;
  kind: "REST" | "MCP" | "A2A" | "SANDBOX";
  address: string;
}
const KINDS = {
  REST: "Web API with an OpenAPI file",
  MCP: "MCP server",
  A2A: "Agent of another platform (A2A)",
  SANDBOX: "Sandbox for code and web pages",
};
const METHODS = {
  NONE: "No sign-in",
  API_KEY: "Key in a header",
  BEARER: "Token",
  OAUTH_CLIENT: "OAuth client",
};

export function ConnectApp({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }) {
  const [form, setForm] = useState({
    name: "",
    kind: "REST" as Connection["kind"],
    address: "",
    secret: "",
    openApi: "",
  });
  const [login, setLogin] = useState({
    method: "API_KEY" as keyof typeof METHODS,
    header: "x-api-key",
    tokenUrl: "",
    clientId: "",
  });
  const isSandbox = form.kind === "SANDBOX";
  const connect = useChange(
    async () => {
      const made = await api.post<Connection>("tools", "connections", {
        name: form.name,
        kind: form.kind,
        address: form.address,
        login: isSandbox ? { method: "NONE" } : login,
        secret: form.secret || null,
      });
      // A connection without tools is of no use, so both steps are one click.
      await api.post("tools", `connections/${made.connectionId}/import`, { openApi: form.openApi || null });
    },
    { done: "The app is connected. Check how dangerous each tool is", refresh: ["tools"], then: onClose },
  );
  const text = (name: keyof typeof form) => ({
    value: form[name],
    onChange: (event: { target: { value: string } }) => setForm({ ...form, [name]: event.target.value }),
  });
  return (
    <Dialog
      title="Connect an app"
      text="The secret is locked at once. No agent and no person can read it again."
      isOpen={isOpen}
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          connect.mutate(undefined);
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
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Sign-in">
                <Select
                  value={login.method}
                  onChange={(event) =>
                    setLogin({ ...login, method: event.target.value as keyof typeof METHODS })
                  }
                >
                  {Object.entries(METHODS).map(([key, title]) => (
                    <option key={key} value={key}>
                      {title}
                    </option>
                  ))}
                </Select>
              </Field>
              {login.method !== "NONE" && (
                <Field label="Secret">
                  <Input required type="password" autoComplete="off" {...text("secret")} />
                </Field>
              )}
              {login.method === "API_KEY" && (
                <Field label="Header">
                  <Input
                    required
                    value={login.header}
                    onChange={(event) => setLogin({ ...login, header: event.target.value })}
                  />
                </Field>
              )}
              {login.method === "OAUTH_CLIENT" && (
                <>
                  <Field label="Client ID">
                    <Input
                      required
                      value={login.clientId}
                      onChange={(event) => setLogin({ ...login, clientId: event.target.value })}
                    />
                  </Field>
                  <Field label="Address for tokens">
                    <Input
                      required
                      type="url"
                      value={login.tokenUrl}
                      onChange={(event) => setLogin({ ...login, tokenUrl: event.target.value })}
                    />
                  </Field>
                </>
              )}
            </div>
          </>
        )}
        {form.kind === "REST" && (
          <Field label="OpenAPI file" hint="Paste the JSON here. Each operation becomes a tool.">
            <Textarea required className="min-h-32 font-mono text-xs" {...text("openApi")} />
          </Field>
        )}
        <div className="flex justify-end">
          <Button look="main" type="submit" isBusy={connect.isPending}>
            Connect
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
