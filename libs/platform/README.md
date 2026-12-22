# Platform library

**What does it do?** It holds what every Java service needs in the same way: who is asking (`security`), whose data it is
(`tenant`), errors, the audit log, locked secrets, signatures, files, and calls between services (`contract`).

**How do I run it?** It is a library. `mvn -pl libs/platform verify` runs its tests.

**Where do I start reading?** `SecurityConfig` and `TenantSession`.

**What does it depend on?** The agent spec.

**What do I do when it breaks?** It touches every service, so run `make test` and `make test-whole` after a change.
