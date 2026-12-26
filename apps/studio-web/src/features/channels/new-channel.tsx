"use client";

import { useState } from "react";
import { SecretField } from "./secret-field";
import { isOpenToStrangers, KINDS, type Channel, type Kind } from "./kinds";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import { Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

export function NewChannel({ agentId, onMade }: { agentId: string; onMade: (channel: Channel) => void }) {
  const [kind, setKind] = useState<Kind>("WEBSITE");
  const [name, setName] = useState("");
  const [secret, setSecret] = useState("");
  const [token, setToken] = useState("");
  const [senders, setSenders] = useState("");
  const [account, setAccount] = useState("");
  const [mostPerDay, setMostPerDay] = useState(500);
  const add = useChange(
    () =>
      api.post<Channel>("runtime", "channels", {
        agentId,
        kind,
        name,
        signingSecret: secret || null,
        botToken: token || null,
        allowedSenders: senders.split(kind === "WHATSAPP" ? /[,;\n]+/ : /[\s,]+/).filter(Boolean),
        mostPerDay: isOpenToStrangers(kind) ? mostPerDay : null,
        account: account || null,
      }),
    {
      done: "The channel is open",
      refresh: ["runtime"],
      then: (channel) => {
        onMade(channel);
        setName("");
        setSecret("");
        setToken("");
        setSenders("");
        setAccount("");
      },
    },
  );
  return (
    <Card className="p-4">
      <form
        className="grid gap-3 sm:grid-cols-2"
        onSubmit={(event) => {
          event.preventDefault();
          add.mutate(undefined);
        }}
      >
        <Field label="From">
          <Select value={kind} onChange={(event) => setKind(event.target.value as Kind)}>
            {(Object.keys(KINDS) as Kind[]).map((key) => (
              <option key={key} value={key}>
                {KINDS[key]}
              </option>
            ))}
          </Select>
        </Field>
        <Field label={kind === "WEBSITE" ? "Title of the chat" : "Name"}>
          <Input
            required
            value={name}
            placeholder={kind === "WEBSITE" ? "Ask our shop" : "New invoices"}
            onChange={(event) => setName(event.target.value)}
          />
        </Field>
        {kind === "SLACK" && (
          <>
            <SecretField label="Signing secret of the Slack app" value={secret} onChange={setSecret} />
            <SecretField label="Bot token, to answer in Slack" value={token} onChange={setToken} />
          </>
        )}
        {kind === "EMAIL" && (
          <Field label="Who may write" hint="Addresses or domains, such as @example.com">
            <Input required value={senders} onChange={(event) => setSenders(event.target.value)} />
          </Field>
        )}
        {kind === "WHATSAPP" && (
          <>
            <Field label="ID of your phone number" hint="In the Meta app, under WhatsApp, API setup">
              <Input
                required
                pattern="[0-9]{6,20}"
                inputMode="numeric"
                value={account}
                onChange={(event) => setAccount(event.target.value.trim())}
              />
            </Field>
            <SecretField
              label="App secret"
              hint="In the Meta app, under App settings, Basic"
              value={secret}
              onChange={setSecret}
            />
            <SecretField
              label="Access token"
              hint="Of a system user, so that it does not end after a day"
              value={token}
              onChange={setToken}
            />
            <Field
              label="Who may write"
              hint="Phone numbers with a comma between them. Empty means everybody"
            >
              <Input
                placeholder="+919876543210"
                value={senders}
                onChange={(event) => setSenders(event.target.value)}
              />
            </Field>
          </>
        )}
        {kind === "WEBSITE" && (
          <Field label="Websites that show the chat" hint="Such as www.example.com, with spaces between them">
            <Input required value={senders} onChange={(event) => setSenders(event.target.value)} />
          </Field>
        )}
        {isOpenToStrangers(kind) && (
          <>
            <Field
              label="Most messages in 24 hours"
              hint="Everybody can write there, so this keeps the cost down"
            >
              <Input
                required
                type="number"
                min={1}
                max={100000}
                value={mostPerDay}
                onChange={(event) => setMostPerDay(event.target.valueAsNumber || 1)}
              />
            </Field>
            <p className="text-xs text-muted sm:col-span-2">
              Strangers talk with this agent. Give it only documents that everybody may read, and tools that
              need no role.
            </p>
          </>
        )}
        <div className="flex items-end sm:col-span-2">
          <Button look="main" type="submit" isBusy={add.isPending}>
            Open the channel
          </Button>
        </div>
      </form>
    </Card>
  );
}
