# Connecting apps

An admin opens **Tools**, chooses **Connect an app** and picks one from the list. There are three ways in.

| Way | Apps | What you need |
| --- | --- | --- |
| Sign in at once | Notion, Canva, Miro, Attio, Todoist, Supabase, Linear, Intercom | An account. Provena introduces itself to the app |
| Register, then sign in | Gmail, Google Calendar, Drive, Docs and Sheets, Slack, Microsoft 365 | A client ID and secret, made once at the maker of the app |
| A key | GitHub, Jira and Confluence, Stripe, Airtable, monday.com, Zapier, and also Linear and Intercom | A key or token of the app |

Any other app works through **Another app**: a web API with an OpenAPI file, an MCP server, or an agent that speaks A2A.

**Use an own account for agents.** An agent has the rights of whoever signed in. A separate account with few rights keeps a
mistake small, and the app then shows what an agent did and what a person did.

## Registering Provena

The window in the studio shows these steps too, with the right address and rights to copy. The address that the app sends
you back to is always `<address of your studio>/tools/signed-in`.

**Google**

1. Open the [Google Cloud console](https://console.cloud.google.com/auth/clients) and choose a project. Switch on the API of
   the app and its MCP API, such as Gmail API and Gmail MCP API.
2. Fill in the consent screen. Choose Internal if your company uses Google Workspace. An external app in testing loses its
   sign-in after seven days.
3. Create a client of the type **Web application** and add the address above as authorized redirect URI.
4. Copy the client ID and secret into the studio. One client is enough for all Google apps.

**Slack**

1. Create an app from scratch at [api.slack.com/apps](https://api.slack.com/apps). An internal app is enough.
2. Allow it to use the [Slack MCP server](https://docs.slack.dev/ai/slack-mcp-server/).
3. Under OAuth & Permissions, add the address above as redirect URL and the user token scopes from the window.
4. Copy the client ID and secret from Basic Information. Slack wants an address with `https`.

**Microsoft 365**

1. In [Entra](https://entra.microsoft.com), open App registrations, then New registration.
2. Under Authentication, add the platform Web with the address above.
3. Under API permissions, add the delegated Microsoft Graph permissions from the window. An admin may have to agree.
4. Create a client secret, and copy its value and the two IDs from the overview page.

## What happens with the sign-in

- Only an admin can connect an app. The tokens are locked with the key of the company, and nobody can read them again.
- Short tokens are renewed by themselves, also at night. Two calls at the same time never use the same renewal twice.
- When the app takes the rights away, **Tools** shows "Sign-in has ended". An agent is told that nothing was sent. An admin
  chooses **Sign in again**, and all settings of the tools stay.
- Provena checks that the answer comes from the server where the person went, and never sends a token to another app.

The code: `SignInService` and `AppTokenService` in `services/tool-gateway`, and `sign-in-apps.ts` in the studio.
