"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import { Card, Code, Empty, Loading, Note, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange, useRead } from "@/lib/use-api";

type Kind = "WEBHOOK" | "EMAIL" | "SLACK" | "A2A";
interface Channel {
  channelId: string;
  agentId: string;
  kind: Kind;
  name: string;
  path: string;
  secret: string | null;
}
const KINDS: Record<Kind, string> = {
  WEBHOOK: "Another app (webhook)",
  EMAIL: "Email",
  SLACK: "Slack",
  A2A: "Agent of another platform (A2A)",
};

export default function ChannelsPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const channels = useRead<Channel[]>("runtime", "channels");
  const [made, setMade] = useState<Channel>();
  const remove = useChange((channelId: string) => api.delete("runtime", `channels/${channelId}`), {
    done: "The channel is closed",
    refresh: ["runtime"],
  });
  const mine = channels.data?.filter((channel) => channel.agentId === agentId);
  return (
    <div className="mx-auto max-w-3xl space-y-6 p-6 lg:p-8">
      <PageHead title="Channels" text="Doors through which events and messages reach this agent." />
      {made?.secret && (
        <Note tone="warn">
          Copy this secret now. It is not shown again.{" "}
          {made.kind === "A2A"
            ? "The other agent sends it as its bearer token. Everybody can read the name of this channel."
            : "The sender signs every message with it."}
          <div className="mt-2">
            <Code>{`${made.kind === "A2A" ? "Address of the agent" : "Path"}: ${made.path}\nSecret: ${made.secret}`}</Code>
          </div>
        </Note>
      )}
      <NewChannel agentId={agentId} onMade={setMade} />
      {!mine && <Loading error={channels.error} />}
      {mine?.length === 0 && (
        <Empty title="No channels yet">People can always start the agent here in the studio.</Empty>
      )}
      {!!mine?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {mine.map((channel) => (
              <li key={channel.channelId} className="flex items-center gap-3 px-4 py-3">
                <span className="min-w-0 flex-1">
                  <span className="block font-medium">{channel.name}</span>
                  <span className="block truncate font-mono text-xs text-muted">{channel.path}</span>
                </span>
                <span className="text-xs text-muted">{KINDS[channel.kind]}</span>
                <Button
                  small
                  look="quiet"
                  aria-label={`Close ${channel.name}`}
                  onClick={() => remove.mutate(channel.channelId)}
                >
                  <Trash2 className="size-4" />
                </Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
    </div>
  );
}

function NewChannel({ agentId, onMade }: { agentId: string; onMade: (channel: Channel) => void }) {
  const [kind, setKind] = useState<Kind>("WEBHOOK");
  const [name, setName] = useState("");
  const [secret, setSecret] = useState("");
  const [token, setToken] = useState("");
  const [senders, setSenders] = useState("");
  const add = useChange(
    () =>
      api.post<Channel>("runtime", "channels", {
        agentId,
        kind,
        name,
        signingSecret: secret || null,
        botToken: token || null,
        allowedSenders: senders.split(/[\s,]+/).filter(Boolean),
      }),
    {
      done: "The channel is open",
      refresh: ["runtime"],
      then: (channel) => {
        onMade(channel);
        setName("");
        setSecret("");
        setToken("");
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
        <Field label="Name">
          <Input
            required
            value={name}
            placeholder="New invoices"
            onChange={(event) => setName(event.target.value)}
          />
        </Field>
        {kind === "SLACK" && (
          <>
            <Field label="Signing secret of the Slack app">
              <Input
                required
                type="password"
                autoComplete="off"
                value={secret}
                onChange={(event) => setSecret(event.target.value)}
              />
            </Field>
            <Field label="Bot token, to answer in Slack">
              <Input
                required
                type="password"
                autoComplete="off"
                value={token}
                onChange={(event) => setToken(event.target.value)}
              />
            </Field>
          </>
        )}
        {kind === "EMAIL" && (
          <Field label="Who may write" hint="Addresses or domains, such as @example.com">
            <Input required value={senders} onChange={(event) => setSenders(event.target.value)} />
          </Field>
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
