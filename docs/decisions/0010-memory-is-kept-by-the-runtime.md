# 10. Memory is kept by the runtime, and belongs to somebody

**Decision.** The runtime keeps what an agent remembers, as short texts in the database. Each memory belongs to one agent,
and to one person if a person took part. The spec says which kinds an agent may keep. The runtime decides who sees them.

**Why.** An agent that starts from zero each time repeats its mistakes. But a memory is also a way for one person to read
about another, and a way for a trick in an email to work weeks later. If the model decided what is safe to keep and to
show, both would happen. So the owner of a memory and its trust come from the run, and the model cannot choose them.

**What follows from it.** Memories from runs with text from outside stay marked until a manager confirms them. Test runs do
not touch the memory, so a test gives the same result tomorrow. Past cases are written by the platform and not by the agent.

**What it costs.** The search compares words and not meaning. That needs no model call and works the same everywhere, and
300 short texts are few. If that is not enough, the knowledge service can search them later without a change to the spec.
