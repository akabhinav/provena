# How to build a good agent

Choose **New agent** and say what it should do, as you would to a new colleague. You can also start from
an example. Under **Works at once** are 50 agents, five for each part of a company, that need no app and no documents: they
read what you paste. Each has rules, limits and two test cases, one of which must never fail. They were tested only with the
simulated model, so test each with your real one before people use it.

## From one wish to a plan

1. **The wish.** What comes in, what should come out, and what must never happen.
2. **Questions**, at most three and only once. They are about things that change the design, such as who approves a payment.
3. **The plan.** What the agent does and never does, which apps and documents it may use and how free it is with each, when
   the work is done well, its test cases, and what you must connect first. Say what should be different, or change it later.
4. **The agent.** Nothing exists before you choose **Create this agent**. The test cases that you leave ticked count at once.

A model writes the plan, and fixed rules check it. A tool that changes something always gets a person who decides, unless you
set a limit. Every new agent starts by only suggesting. The part "What it may touch" is read from the design itself, not from
the words of the model.

## Instructions that work

The box "What it does, and what it must never do" is the prompt. Good instructions have, in this order:

| Part | Example |
|---|---|
| The result | Pay supplier invoices that match their purchase order |
| The steps, one per line | Read the invoice. Read its purchase order. Compare supplier and amount |
| When it is done | Done when the payment is scheduled, or when you have said what differs |
| What it must never do | Never pay a part of an invoice |
| What to do if something is missing | If there is no purchase order, say so and stop |

Leave out what any clever person knows. **Write it better** suggests a clearer text. **See the whole prompt** shows word for
word what the model reads, with the rules of the company, what Provena adds, and how long all of it is.

A sentence is not a lock. A model can overlook it. Amounts, approvals and tools have settings of their own, and the gateway
keeps them even if the model is tricked.

## Rules without exceptions

Under **Always do this** and **Never do this** you write up to ten short rules each, for example "Never promise a delivery
date". They win over the instructions.

With **A second model reads each answer first**, another model compares each answer with these rules and with the rules of the
company. It also stops insults, answers that treat people differently because of who they are, and help with hurting somebody.
A bad answer does not go out: the agent hears what was wrong and gets one more try. If that is bad too, the run ends without
an answer. Every check is a step in the timeline, with its cost.

The check is on for new agents. It costs one short question to a fast model, and answers then come whole and not word by word.
A model can be wrong here too, so amounts and approvals still belong into the settings of a tool. In a workflow with fixed
steps, the agents that do its steps are checked, not the workflow. Agents with your own code check their answers themselves.

## Skills

A skill says how to do one kind of work, for example refunds. The agent always sees its name and when to use it, and reads the
rest only when it needs it. So an agent can know a lot, and its prompt stays short. Add one under "Add something that it can
use". Good skills have steps, things to watch out for, and a check at the end. The timeline of a run shows which skill was
read. Skills belong to a version, so they are tested and signed like everything else. A workflow follows fixed steps and
cannot read skills. Give them to the agents that do its steps.

| What you want to tell it | Where it goes |
|---|---|
| What the agent is for | Instructions |
| How to do one kind of work | Skill |
| What it must always or never say | Always and never |
| What is true for every agent | Rules of the company |
| Long texts to look things up in | Knowledge |
| What it learns during the work | Memory |
| What it must not be able to do | Limits and approvals of a tool |

## Rules of the company

An admin writes them once under **Company**. Every agent reads them after its own instructions, and they win over those. A
change reaches an agent with its next version, because a live agent must not change without a test. The page names the agents
that still work with older rules.

## From mistakes to a better agent

Look at **Quality** after each test and from time to time at the real runs. **Suggest a fix** reads what went wrong and shows
an edit. Accept it, test the draft, and compare the two versions. See [evaluation.md](evaluation.md).

## What we took from others

We read the guides of four well-known agents. All four are mostly for programmers, so we took the ideas that also help a
company, and left out those that would make it less safe.

| Idea | From | Here |
|---|---|---|
| Plan together before the work starts | [Devin](https://devin.ai/agents101), [Warp](https://docs.warp.dev/agents/capabilities/planning/) | The plan of a new agent |
| Say the result, the steps, what is forbidden, and what is needed from the person | [Devin](https://docs.devin.ai/product-guides/creating-playbooks) | The plan, and the advice that the copilot follows |
| Name a check that shows that the work is done | [Devin](https://docs.devin.ai/essential-guidelines/instructing-devin-effectively) | Test cases come with the plan |
| Short names first, details only when needed | [Hermes](https://hermesagent.com/docs/user-guide/features/skills), [Pi](https://www.mariozechner.at/posts/2025-11-30-pi-coding-agent/), [Warp](https://docs.warp.dev/agents/capabilities/skills.md) | Skills |
| Rules that count everywhere | [Warp](https://docs.warp.dev/agents/capabilities/rules.md) | Rules of the company |
| A short prompt, and nothing in it that people cannot see | [Pi](https://www.mariozechner.at/posts/2025-11-30-pi-coding-agent/) | "See the whole prompt" |
| The fixed part of the prompt never changes during a run, so it is cheaper | [Hermes](https://hermesagent.com/docs/developer-guide/prompt-assembly) | It was so before |
| Learn from finished work | [Devin](https://docs.devin.ai/product-guides/session-insights), [Hermes](https://hermesagent.com/docs/user-guide/features/memory) | "Suggest a fix", and [memory](memory.md) |

Not taken over: an agent that works without asking anybody (Pi leaves out approvals on purpose), and an agent that changes its
own skills while it works (Hermes allows that unless you turn it off). In a company, a person should see such a change, and a
test should come first.

## Try it while you build

The builder has two tabs beside the canvas: **Copilot** and **Try it**. In the second one you talk with the draft at once,
before any test. An AI plays your apps there and every approval counts as given, so nothing real is read or changed. Your
documents are the real ones. A draft that was only tried cannot go live: publishing still needs its tests.

A colleague who talks with an agent reads the answer while the model writes it. Two rules hold there:

- With the rule "no personal data", each sentence is masked before it is shown, so the text comes sentence by sentence.
- An agent that must name its sources is checked as a whole first, so its answer comes in one piece.
