# Agent spec

**What does it do?** It says what an agent is. `agent-spec.schema.json` is the contract, the records are the same thing in
Java, and `design` holds the checks that show problems on the canvas.

**How do I run it?** It is a library. `mvn -pl libs/agent-spec verify` runs its tests.

**Where do I start reading?** `AgentSpec`, then `ActionFingerprint`, which ties an approval to exact values.

**What does it depend on?** Nothing of ours, and it must stay so.

**What do I do when it breaks?** A test fails when the schema and the records differ. Change both.
