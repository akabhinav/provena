"use client";

import { Check, Copy } from "lucide-react";
import { useState } from "react";
import type { Channel } from "./kinds";
import { Button } from "@/components/ui/button";

/** The one line that brings the chat to a website. */
export function WebsiteCode({ channel }: { channel: Channel }) {
  const [isCopied, setCopied] = useState(false);
  const copy = async () => {
    const address = `${window.location.origin}/chat.js`;
    await navigator.clipboard.writeText(
      `<script src="${address}" data-channel="${channel.channelId}" async></script>`,
    );
    setCopied(true);
  };
  return (
    <>
      <Button small onClick={copy}>
        {isCopied ? <Check className="size-4" aria-hidden /> : <Copy className="size-4" aria-hidden />}
        {isCopied ? "Copied. Paste it into your website" : "Copy the code"}
      </Button>
      <a
        href={`/site-chat/${channel.channelId}`}
        target="_blank"
        rel="noreferrer"
        className="text-xs text-accent hover:underline"
      >
        Open the chat
      </a>
    </>
  );
}
