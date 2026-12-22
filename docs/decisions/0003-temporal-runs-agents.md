# 3. Temporal runs the agents

**Decision.** Each run is one Temporal workflow. Model calls and tool calls are its activities.

**Why.** A run can wait three days for an approval, and servers die in three days. Temporal remembers each finished step,
so a new server goes on where the old one stopped. We would otherwise write this ourselves, and get it wrong.

**What it asks of us.** Workflow code must do the same thing when it is replayed. So it has no clock, no random numbers and
no network of its own. Before you change the order of steps in a workflow, guard it with `Workflow.getVersion`, because
runs that wait for a person started with the old code. All content is locked before it reaches Temporal, and large texts
live in the object storage.
