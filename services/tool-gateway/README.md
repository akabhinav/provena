# Tool gateway

**What does it do?** It is the only way from an agent to an app. It checks every call, asks for approval when it must, adds
the secret key, and makes sure that nothing happens twice. It also connects apps and lists their tools.

**How do I run it?** `make infra build start`, then `python3 tools/local.py restart tool-gateway` after a change. Port 8082.

**Where do I start reading?** `ToolPolicy`. It is the heart of the platform: all rules in one file. Then `ToolCallService`.

**What does it depend on?** PostgreSQL (schema `tools`), the runtime (to check that an approval is real), the sandbox
manager, and the apps of the customers.

**What do I do when it breaks?** Every decision is in the audit log with its reason. A call with the status `unknown` needs
a person: read the [runbook](../../docs/runbooks/payments-need-a-check.md).
