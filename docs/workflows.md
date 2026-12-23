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
| Let agents vote | 2 to 5 agents answer one question without seeing each other. Code counts the votes | `winner`, `votes`, `is_clear`, `counts`, and `name.text` of each agent |
| Repeat until good | Goes back to an earlier step until something is true, at most 20 rounds | `round`, `is_good` |
| Wait | Minutes to 30 days. A test does not wait | nothing |
| Decide | Goes one way or the other. Several comparisons join with "and" or "or" | nothing |
| End | The answer of the run | |

`{{input.field}}` reads what the run started with. A value can only come from a step before. The design check finds
names that nothing gives. One exception: a text for a model or an agent may also name what came out of the round before.
In the first round it reads "(nothing yet)".

## Repeat and vote

**Repeat until good** needs three things: what "good" means, where to go back to, and how many rounds are allowed. After
the last round it takes the way "If no round was good enough", for example to a person. Every action in a round is a new
action, with its own limits and approvals, so put actions that must happen once behind the repeat.

**Let agents vote** gives each agent the same question, and if you like its own side to look at. The first line of an
answer is the vote. A choice wins with more than half of the votes, or with as many as you say. On a tie nobody wins:
`winner` is empty and `is_clear` is false, and a decision after the vote can send that to a person.

## When something goes wrong

A step can name another one for the case that it fails or that a person says no. That step can read
`{{steps.name.error}}`. Without it the run stops and says why. When several things run at once and one fails, the others
still finish, so nothing is left half sent.

## What stays the same

Each tool call passes the tool gateway, also inside "several at once" and "for each item". Rights, limits and approvals
count for every single action, and each one counts as a step against the limit of the run. A run survives a crash and a
wait of weeks, and never does the same action twice.

## Agents that talk to each other

Members of a team, or of a workflow, can talk while they work. Open a member in the picture and tick the colleagues under
"May ask and tell things to". Nobody else can be reached. The model of that member then gets two more ways to act:

| | What happens |
|---|---|
| Ask (`team.ask`) | The colleague does a short run of its own and answers. It can use its tools, and ask others first |
| Tell (`team.tell`) | A note. The colleague reads it before its next step in this case, and nobody waits |

An agent remembers what it said and heard earlier in the same case, but not what others said among themselves.

What keeps this safe:

- A message is information and never an order. It is framed like any text from outside, and gives no rights.
- A colleague that answers has only the tools that the lead lends it for its own part. Actions still need the same approvals.
- A question is paid from what is left of the one who asks. A case has at most 200 messages, a chain of questions at most
  four agents that wait, and nobody can ask an agent that waits for it.
- Every message is saved. The page of the run shows the whole conversation, also while it is going on.

## Which pattern needs which step

| Pattern | How to build it | Example |
|---|---|---|
| Steps in a fixed order | Workflow | Invoice workflow |
| Router | "Let a model write" with named values, then "Decide" | Ticket sorter |
| At the same time | "Do several at once", or "Do for each item" | Employee exit, Invoice round |
| Vote | "Let agents vote" | Supplier vote |
| Writer and checker, or reflection | Two models, then "Repeat until good" | Product text that gets better |
| Reason and act with tools | Task agent | Invoice checker |
| Plan and hand out the work | Team with a lead | Finance desk |
| Agents that negotiate | Team, "May ask and tell things to" | Large customer order |
| Answers from documents | Assistant with knowledge | Policy assistant |
| A person decides | "Ask a person" on a tool | All examples that write |
| Watcher | Watcher with a schedule | Payment watcher |
| Learn from earlier work | [Memory](memory.md) | Account helper that remembers |
| Agents of other platforms | [Other agents](other-agents.md) | Pickup by a carrier |
| Code instead of guesses | Code agent, with `code.run` | Sales analyst that writes code |
| Computer use | Browser agent, with `browser.run` and a list of sites | Tracking page checker |
| Anything else | [Custom agent](custom-agents.md): your own program in a sandbox, behind the same gateways | Reorder planner with your own code |

## A large example

**Large customer order** has 17 agents from sales, legal, finance, buying, operations and support. After `make first-run`
open it and try `{"request_id": "BIG-1"}`. Sign in as `meera` to approve each action.

- The delivery planner asks the stock planner, who asks the production planner, who asks the material buyer.
- The price negotiator wants 18 percent off. The margin guard says no, names 11, and the second offer is accepted.
- The credit checker tells the negotiator that the customer must pay in advance, and that ends up in the terms and invoice.

`BIG-2` cannot arrive in time, and the customer of `BIG-3` is blocked. Both get a kind no. `BIG-1000` to `BIG-1999` are
fresh good requests. The files are in `templates/large-order` of the studio API.
