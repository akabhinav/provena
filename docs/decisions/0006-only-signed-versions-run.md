# 6. Only signed versions run

**Decision.** The studio signs each version that passed its tests with a private key that only it has. The runtime and the
tool gateway check the signature of each version that they receive.

**Why.** Someone who can write to the runtime's database still cannot give an agent more rights. A rollback, a pause and
the step to "acts alone" are messages with the same signed version inside, so they need no new trust.
