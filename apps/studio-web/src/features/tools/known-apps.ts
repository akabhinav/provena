export interface KnownApp {
  /** Agents see the tools under this short name. */
  name: string;
  title: string;
  text: string;
  /** Where the app listens. More than one means that the admin chooses. */
  addresses: { title: string; address: string }[];
  /** How the app itself calls its key, and how to get one. */
  key: string;
  howTo: string;
  guide: string;
}

const usual = (address: string) => [{ title: "Usual", address }];

/**
 * Apps that run an MCP server of their own and take a key. All addresses come from the pages of
 * their makers, read on 2026-12-26. Apps that only let a person sign in are not here, because an
 * agent works when nobody is there.
 */
export const KNOWN_APPS: KnownApp[] = [
  {
    name: "github",
    title: "GitHub",
    text: "Code, issues and pull requests",
    addresses: usual("https://api.githubcopilot.com/mcp/"),
    key: "Personal access token",
    howTo:
      "In GitHub, open Settings, Developer settings, Personal access tokens. Choose only the repositories that agents need.",
    guide:
      "https://docs.github.com/en/copilot/how-tos/provide-context/use-mcp-in-your-ide/set-up-the-github-mcp-server",
  },
  {
    name: "atlassian",
    title: "Jira and Confluence",
    text: "Tickets, projects and pages",
    addresses: usual("https://mcp.atlassian.com/v2/mcp"),
    key: "API key of a service account",
    howTo: "An Atlassian admin allows keys for the MCP server, makes a service account and creates its key.",
    guide:
      "https://support.atlassian.com/atlassian-rovo-mcp-server/docs/configuring-authentication-via-api-token",
  },
  {
    name: "linear",
    title: "Linear",
    text: "Issues, projects and cycles",
    addresses: [
      { title: "Read and write", address: "https://mcp.linear.app/mcp" },
      { title: "Only read", address: "https://mcp.linear.app/mcp/readonly" },
    ],
    key: "API key",
    howTo: "Create an API key in Linear. A key with only the Read permission is enough if agents only read.",
    guide: "https://linear.app/docs/mcp",
  },
  {
    name: "stripe",
    title: "Stripe",
    text: "Payments, invoices and customers",
    addresses: usual("https://mcp.stripe.com/"),
    key: "Agent API key",
    howTo:
      "Create an agent API key with few permissions, first in a sandbox. Other Stripe keys stop working here on January 11, 2027.",
    guide: "https://docs.stripe.com/mcp",
  },
  {
    name: "airtable",
    title: "Airtable",
    text: "Bases, tables and records",
    addresses: usual("https://mcp.airtable.com/mcp"),
    key: "Personal access token",
    howTo: "Create a token in Airtable, and choose the bases and rights that agents need.",
    guide: "https://airtable.com/developers/agents/mcp/other",
  },
  {
    name: "monday",
    title: "monday.com",
    text: "Boards, items and updates",
    addresses: usual("https://mcp.monday.com/mcp"),
    key: "API token",
    howTo: "In monday.com, click your picture, then Developers and My access tokens.",
    guide: "https://developer.monday.com/api-reference/docs/mcp-api-token",
  },
  {
    name: "intercom",
    title: "Intercom",
    text: "Conversations and contacts",
    addresses: [
      { title: "United States", address: "https://mcp.intercom.com/mcp" },
      { title: "Europe", address: "https://mcp.eu.intercom.com/mcp" },
    ],
    key: "Access token",
    howTo:
      "Use the access token of an app in your Intercom workspace. Workspaces in Australia are not supported.",
    guide: "https://developers.intercom.com/docs/guides/mcp",
  },
  {
    name: "zapier",
    title: "Zapier",
    text: "Gmail, Google Sheets, HubSpot and thousands more",
    addresses: usual("https://mcp.zapier.com/api/v1/connect"),
    key: "Connection token",
    howTo:
      "Make a server at mcp.zapier.com, add the actions that agents may use, and create a connection token.",
    guide: "https://docs.zapier.com/mcp/get-started/authentication",
  },
];
