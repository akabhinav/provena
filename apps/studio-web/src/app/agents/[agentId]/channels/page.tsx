"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { Trash2 } from "lucide-react";
import { KINDS, type Channel } from "@/features/channels/kinds";
import { NewChannel } from "@/features/channels/new-channel";
import { WebsiteCode } from "@/features/channels/website-code";
import { Button } from "@/components/ui/button";
import { Card, Code, Empty, Loading, Note, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange, useRead } from "@/lib/use-api";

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
              <li key={channel.channelId} className="flex flex-wrap items-center gap-3 px-4 py-3">
                <span className="min-w-0 flex-1">
                  <span className="block font-medium">{channel.name}</span>
                  <span className="block truncate font-mono text-xs text-muted">{channel.path}</span>
                </span>
                {channel.kind === "WEBSITE" && <WebsiteCode channel={channel} />}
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
