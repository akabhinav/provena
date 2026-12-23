# 11. Agents of other platforms speak A2A with us

**Decision.** An agent of another platform is a tool of ours when we ask it, and a channel when it asks us. Both use the
open Agent2Agent protocol. There is no special way for "agents".

**Why.** A strange agent is a strange app: we do not know what it read or who controls it. As a tool, its answers count as
text from outside and each call passes the gateway. As a channel, it can start a run and nothing else. So no new rights
were needed. The protocol is open, and other platforms already speak it.

**What follows from it.** Asking another agent counts as a change, because nobody can know what it does with a task. An admin
can lower that for one tool. If an answer gets lost, a person has to look, as the protocol cannot look up a message.

**What it costs.** We wrote the small part that we use ourselves, so a new version of the protocol needs work from us.
