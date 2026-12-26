import type { KnownApp } from "./known-apps";
import microsoft365 from "./microsoft-365.json";

/** Apps where a person signs in. The first ones let Provena introduce itself. */
export const SIGN_IN_APPS: KnownApp[] = [
  atOnce(
    "Notion",
    "Pages, databases and comments",
    "https://mcp.notion.com/mcp",
    "https://developers.notion.com/docs/mcp",
  ),
  atOnce(
    "Canva",
    "Designs, folders and exports",
    "https://mcp.canva.com/mcp",
    "https://www.canva.dev/docs/connect/canva-mcp-server-setup/",
  ),
  atOnce(
    "Miro",
    "Boards and what is on them",
    "https://mcp.miro.com/",
    "https://developers.miro.com/docs/miro-mcp",
  ),
  atOnce(
    "Attio",
    "Companies, people and deals",
    "https://mcp.attio.com/mcp",
    "https://docs.attio.com/mcp/overview",
  ),
  atOnce(
    "Todoist",
    "Tasks and projects",
    "https://ai.todoist.net/mcp",
    "https://developer.todoist.com/api/v1/",
  ),
  atOnce(
    "Supabase",
    "Projects, tables and SQL",
    "https://mcp.supabase.com/mcp",
    "https://supabase.com/docs/guides/getting-started/mcp",
  ),
  google("Gmail", "Read mails and write drafts", "gmailmcp", ["gmail.readonly", "gmail.compose"]),
  google("Google Calendar", "Events and free times", "calendarmcp", [
    "calendar.calendarlist.readonly",
    "calendar.events",
  ]),
  google("Google Drive", "Find and read files", "drivemcp", ["drive.readonly", "drive.file"]),
  google("Google Docs", "Read and write documents", "docsmcp", ["documents"]),
  google("Google Sheets", "Read and write tables", "sheetsmcp", ["spreadsheets"]),
  {
    name: "slack",
    title: "Slack",
    text: "Search, read and send messages",
    addresses: [{ title: "Usual", address: "https://mcp.slack.com/mcp" }],
    signIn: {
      page: "https://api.slack.com/apps",
      steps: [
        "Create an app from scratch, and choose your workspace. An internal app is enough.",
        "In the settings of the app, allow it to use the Slack MCP server.",
        "Under OAuth & Permissions, add the address below as a redirect URL, and add the user token scopes that are listed below.",
        "Under Basic Information, copy the client ID and the client secret.",
      ],
      signInUrl: "https://slack.com/oauth/v2_user/authorize",
      tokenUrl: "https://slack.com/api/oauth.v2.user.access",
      scope: "search:read.public channels:read channels:history chat:write users:read",
    },
    guide: "https://docs.slack.dev/ai/slack-mcp-server/",
  },
  {
    name: "microsoft",
    title: "Microsoft 365",
    text: "Outlook mail and calendar, OneDrive files, Teams channels",
    addresses: [{ title: "Usual", address: "https://graph.microsoft.com/v1.0" }],
    openApi: microsoft365,
    signIn: {
      page: "https://entra.microsoft.com",
      steps: [
        "Open App registrations, then New registration. Choose accounts in this directory only.",
        "Under Authentication, add the platform Web with the address below as redirect URI.",
        "Under API permissions, add the delegated Microsoft Graph permissions that are listed below. An admin of your directory may have to agree to them.",
        "Under Certificates & secrets, create a client secret and copy its value at once.",
        "On the overview page, copy the application (client) ID and the directory (tenant) ID.",
      ],
      signInUrl: "https://login.microsoftonline.com/{directory}/oauth2/v2.0/authorize",
      tokenUrl: "https://login.microsoftonline.com/{directory}/oauth2/v2.0/token",
      scope:
        "offline_access User.Read Mail.Read Mail.Send Calendars.ReadWrite Files.Read.All Team.ReadBasic.All Channel.ReadBasic.All ChannelMessage.Send",
    },
    guide: "https://learn.microsoft.com/en-us/graph/auth-register-app-v2",
  },
];

function atOnce(title: string, text: string, address: string, guide: string): KnownApp {
  return {
    name: nameOf(title),
    title,
    text,
    addresses: [{ title: "Usual", address }],
    signIn: "at once",
    guide,
  };
}

/** All Google apps want the same registration. Each needs only its own rights. */
function google(title: string, text: string, host: string, rights: string[]): KnownApp {
  return {
    name: nameOf(title),
    title,
    text,
    addresses: [{ title: "Usual", address: `https://${host}.googleapis.com/mcp/v1` }],
    signIn: {
      page: "https://console.cloud.google.com/auth/clients",
      steps: [
        `Choose a project, and switch on the API and the MCP API of ${title} for it.`,
        "Fill in the consent screen. Choose Internal if your company uses Google Workspace.",
        "Create a client of the type Web application, and add the address below as authorized redirect URI.",
        "Copy the client ID and the client secret. The same client works for all Google apps.",
      ],
      // Without these two, Google gives no right to go on when nobody is there.
      signInUrl: "https://accounts.google.com/o/oauth2/v2/auth?access_type=offline&prompt=consent",
      tokenUrl: "https://oauth2.googleapis.com/token",
      scope: rights.map((right) => `https://www.googleapis.com/auth/${right}`).join(" "),
    },
    guide: "https://developers.google.com/workspace/guides/configure-mcp-servers",
  };
}

function nameOf(title: string) {
  return title.toLowerCase().replaceAll(" ", "_");
}
