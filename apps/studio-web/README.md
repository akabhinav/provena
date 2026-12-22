# Studio web

**What does it do?** It is what people see: the canvas, the copilot, tests, releases, approvals, runs, documents and tools.

**How do I run it?** `make infra build start`, or `pnpm dev` here for changes that show at once. Port 3000. `pnpm dev` needs
`AUTH_CLIENT_SECRET=studio-web-local-secret` and any 64 hex digits as `AUTH_SECRET`.

**Where do I start reading?** `src/app` has one folder for each page. `src/features/builder/builder.tsx` is the canvas page.
`src/app/api/[service]/[...path]/route.ts` is the only way to the services: the browser never sees a token.

**What does it depend on?** Keycloak for the sign-in, and the five services with a public API.

**What do I do when it breaks?** An unexpected error shows a short code. Look for it in the log of the service. If the sign-in goes in circles, compare the clock of your machine and the addresses in `lib/server/settings.ts`.
