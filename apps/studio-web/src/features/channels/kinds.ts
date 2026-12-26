export type Kind = "WEBSITE" | "EMAIL" | "SLACK" | "WEBHOOK" | "A2A";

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
  EMAIL: "Email",
  SLACK: "Slack",
  WEBHOOK: "Another app (webhook)",
  A2A: "Agent of another platform (A2A)",
};
