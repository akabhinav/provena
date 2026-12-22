# Workflows

Use a workflow when the order of the work is known: every run then takes the same path, and a model only helps where
somebody has to read, write or judge. Use a task agent when the agent should find the path itself. Both can be combined,
because a step can hand work to another agent.

## Build one

1. **New agent**, then an example of your domain, or **Start from nothing** and **Workflow**.
2. Add a step. It opens at once, and the next one that you add stands behind it.
3. Drag a line from one step to another to change the order, or choose the next step in the panel.
4. Follow the line under the picture. It names everything that is still missing, and a click leads there.
5. Write a test case, test the draft and publish it.

The copilot can also draft all steps from a description. You see its edit before it counts.

## Kinds of steps

| Step | What it does | Later steps can read |
|---|---|---|
| Use a tool | One action in an app of the company | `{{steps.name.field}}` |
| Let a model write | A text, or named values (text, number, yes or no, list) | `{{steps.name.text}}` or `{{steps.name.value}}` |
| Hand to an agent | One task for another published agent | `{{steps.name.text}}` |
| Do several at once | Up to 10 tools or agents at the same time | `{{steps.name.part.field}}` |
| Do for each item | The same action for every item of a list. It calls the item `{{item}}` | `results`, `done`, `failed` |
| Wait | Minutes to 30 days. A test does not wait | nothing |
| Decide | Goes one way or the other. Several comparisons join with "and" or "or" | nothing |
| End | The answer of the run | |

`{{input.field}}` reads what the run started with. A value can only come from a step before. The design check finds
names that nothing gives.

## When something goes wrong

A step can name another one for the case that it fails or that a person says no. That step can read
`{{steps.name.error}}`. Without it the run stops and says why. When several things run at once and one fails, the others
still finish, so nothing is left half sent.

## What stays the same

Each tool call passes the tool gateway, also inside "several at once" and "for each item". Rights, limits and approvals
count for every single action, and each one counts as a step against the limit of the run. A run survives a crash and a
wait of weeks, and never does the same action twice.
