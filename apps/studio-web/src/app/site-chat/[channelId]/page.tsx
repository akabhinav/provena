"use client";

import dynamic from "next/dynamic";
import { useParams } from "next/navigation";

// The talk is known only to the browser of the visitor, so the server cannot draw it.
const SiteChat = dynamic(() => import("@/features/site-chat/site-chat").then((file) => file.SiteChat), {
  ssr: false,
});

/** Strangers see this page, inside the website of the company. */
export default function SiteChatPage() {
  return <SiteChat channelId={useParams<{ channelId: string }>().channelId} />;
}
