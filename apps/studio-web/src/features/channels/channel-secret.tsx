import type { Channel } from "./kinds";
import { Code, Note } from "@/components/ui/parts";

/** What a person has to enter at the other side. It is there only once, right after the channel is made. */
export function ChannelSecret({ channel }: { channel: Channel }) {
  if (channel.kind === "WHATSAPP") {
    return (
      <Note tone="warn">
        One step is left, at Meta. Open your app there, choose WhatsApp, Configuration, and enter these two.
        Then subscribe to the field &quot;messages&quot;. The word is not shown again.
        <div className="mt-2">
          <Code>{`Callback URL: ${window.location.origin}${channel.path}\nVerify token: ${channel.secret}`}</Code>
        </div>
      </Note>
    );
  }
  const isAgent = channel.kind === "A2A";
  return (
    <Note tone="warn">
      Copy this secret now. It is not shown again.{" "}
      {isAgent
        ? "The other agent sends it as its bearer token. Everybody can read the name of this channel."
        : "The sender signs every message with it."}
      <div className="mt-2">
        <Code>{`${isAgent ? "Address of the agent" : "Path"}: ${channel.path}\nSecret: ${channel.secret}`}</Code>
      </div>
    </Note>
  );
}
