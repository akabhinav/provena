# Studio API

**What does it do?** Everything before an agent goes live: drafts, the copilot, test cases, versions, the release gate,
and the marketplace. It signs versions that passed.

**How do I run it?** `make infra build start`, then `python3 tools/local.py restart studio-api` after a change. Port 8080.

**Where do I start reading?** `BuildAgentService` for drafts, `TestVersionService` and `ReleaseRules` for the gate, and
`PublishService` for the way to production.

**What does it depend on?** PostgreSQL (schema `studio`), the runtime (it runs the tests), the model gateway (copilot), and
the lists of tools and collections.

**What do I do when it breaks?** A version that stays in `TESTING` waits for the runtime: look at its log. A version that is
published but not live is still in the table `release_outbox`, and is sent again until the other side has it.
