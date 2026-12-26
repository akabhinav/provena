export type Kind = "WEBSITE" | "EMAIL" | "SLACK" | "WEBHOOK" | "A2A" | "WHATSAPP";

export interface Channel {
  channelId: string;
  agentId: string;
  kind: Kind;
  name: string;
  path: string;
  secret: string | null;
}

export const KINDS: Record<Kind, string> = {
  WEBSITE: "Chat on your website",
  WHATSAPP: "WhatsApp",
  EMAIL: "Email",
  SLACK: "Slack",
  WEBHOOK: "Another app (webhook)",
  A2A: "Agent of another platform (A2A)",
};

/** Everybody can write there, so these channels have a daily end. */
export const isOpenToStrangers = (kind: Kind) => kind === "WEBSITE" || kind === "WHATSAPP";
