# Agent runtime

**What does it do?** It runs agents. It queues runs fairly between companies, asks models, asks for tools, waits for
people, and saves every step. It also receives webhooks, emails and Slack messages, and starts agents on a schedule.

**How do I run it?** `make infra build start`, then `python3 tools/local.py restart agent-runtime` after a change. Port 8081.

**Where do I start reading?** `AgentRunWorkflowImpl`, then `AgentLoop`. They read like the story of a run. `StartRunService`
shows how one begins, and `ToolDesk` how one action is asked for, approved and sent.

**What does it depend on?** PostgreSQL (schema `runtime`), Temporal, Valkey for live events, and the model gateway, the
tool gateway, the knowledge service and the sandbox manager.

**What do I do when it breaks?** Open http://localhost:8233 and look for the run by its ID. Temporal shows every step and
every error. A run that waits in the queue has the status `QUEUED`: look at the limits of its company.
