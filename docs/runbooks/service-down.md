# A service is down

1. **See what is wrong.** `kubectl -n provena get pods`, then `kubectl -n provena logs deploy/NAME --tail 100`.
2. **Is it new?** If it began with a release, go back: revert the commit that changed the tag, and Argo CD does the rest. Database changes only ever add
   things, so the version before still works.
3. **Is it below us?** Look at the database, the cache and Temporal. All services wait and try again when one of them comes
   back.

What people notice, and what happens to the runs:

| Down | People see | Runs |
|---|---|---|
| `studio-web`, `studio-api` | No studio | Go on |
| `agent-runtime` | Runs stand still | Go on where they stopped when it is back |
| `tool-gateway` | Actions wait | Try again. Nothing happens twice |
| `model-gateway` | Answers wait | Try again for some minutes, then fail with a clear reason |
| `knowledge` | Searches wait | Try again |
| `sandbox-manager` | Code steps fail | The agent sees the error and may go on without it |
