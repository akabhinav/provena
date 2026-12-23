# How we write code here

Code is read far more often than it is written. A new colleague should understand any file in one sitting.

- **One way down.** A controller calls a service. A service calls repositories and clients. `rules` classes decide, and
  do nothing else: no database, no network, no clock. ArchUnit tests fail the build if a class goes around this.
- **Small.** A method has at most 30 lines and four parameters. A file has at most 300 lines. Checkstyle and ESLint check it.
- **Plain names.** `StartQueuedRunsService`, not `RunManager`. A test name is a full sentence.
- **Comments say why.** What the code does is in the code. Every public type has one sentence that says what it is for.
- **Records that never change.** No setters and no Lombok.
- **No transaction around a network call.** A slow app must not hold a database connection.
- **Every table with data of customers** calls `protect_tenant_table` in its migration. Queue tables are the exception,
  and hold only IDs.
- **Errors for people.** The message of a `PlatformException` is shown to a person. Write what they can do now.

Generated code follows the same rules as code from people, and the same review.

## Where does my change go?

| You want to | Start here |
|---|---|
| Add a field to agents | `agent-spec.schema.json`, `AgentSpec`, `lib/types.ts`, then a panel in `features/builder` |
| Add a kind of step to workflows | `FixedStep`, the schema and `StepsMustBeComplete`, then `StepWork` in the runtime and `panel-step.tsx` |
| Add an example agent | A file in `templates/<domain>` of the studio API. `TemplateServiceTest` checks it |
| Add a rule for tool calls | `ToolPolicy` and its test |
| Add a model provider | `application.yml` of the model gateway. Only an API unlike OpenAI's needs a new `ProviderClient` |
| Add a channel | `ReceiveEventService` and `ReplyService` in the runtime |
| Add a kind of file | `loading/parsing.py` in the knowledge service |
| Change a table | A new migration. Never edit an old one |
| Change a workflow | Read [decision 3](decisions/0003-temporal-runs-agents.md) first. Runs that started before must still work |
