# 1. An agent is data, not code

**Decision.** An agent is a spec in JSON. The canvas draws it, the copilot edits it, tests score it, and one runtime runs
it. The platform never generates a program for an agent.

**Why.** A spec can be compared, checked and rolled back. A security fix in the runtime protects every agent at once.
Generated programs would each need their own review and their own fix.

**What it costs.** Something that the spec cannot say needs a change of the platform. For those cases there are custom
agents, which run a container of the customer inside a sandbox, with the same gateways around it.
