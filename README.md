# Provena

Companies build, test, publish and safely run AI agents here. An agent is data (a spec), never generated code. It can
use the apps of the company, but every action passes one gateway that checks rights, limits and records, and asks a
person when it should.

## Try it

You need Docker, Java 25, Maven, Python 3.14 with uv, Node 26 with pnpm 12, and 6 GB of free memory.

```
make first-run
```

Then open http://localhost:3000. Everything runs on your machine with a simulated model, so it costs nothing and needs
no account. The password of every local person is `provena`.

| Person | Company | May |
|---|---|---|
| `asha` | Lotus Foods | build and publish agents |
| `meera` | Lotus Foods | also approve actions, and let an agent act alone |
| `dev` | Lotus Foods | also connect apps and change the company, and review the marketplace |
| `lena` | Nordlicht GmbH | everything in another company, to see that nothing leaks |

A good first tour: sign in as `asha`, open **Invoice checker**, choose **Try it** and write `Check invoice INV-1101`.
Then sign in as `meera` in a private window and decide in **Approvals**.

A second one shows a larger project: open **New hire onboarding**, look at its steps, and try it with
`{"employee_id": "EMP-1"}`. It reads the employee, then prepares the account, the laptop and the payroll at the same time.

The largest one is **Large customer order**: 17 agents that ask, tell and negotiate with each other. Try it with
`{"request_id": "BIG-1"}`, approve as `meera`, and read the conversation on the page of the run.

## What people build with it

The studio has 24 single examples and one large project to start from. Each part of a company has at least two: HR,
payroll, IT, finance, procurement, customer support, sales, legal, marketing and operations. The platform itself knows
nothing about these parts. An example is only a spec with test cases, so any other part of a company works the same way.

A larger process is a workflow of fixed steps, drawn on the canvas. [Workflows](docs/workflows.md) explains every kind of
step.

To use a real model, such as DeepSeek through Sarvam AI, read [Real models](docs/real-models.md).

## How it fits together

```
 browser ── studio-web ──┬── studio-api ───── drafts, tests, versions, marketplace
                         ├── agent-runtime ── runs, approvals, channels (on Temporal)
 other apps ── hooks ────┘        │
                                  ├── model-gateway ──── AI providers
                                  ├── tool-gateway ───── apps of the company
                                  ├── knowledge ──────── documents
                                  └── sandbox-manager ── code, browser, custom agents
```

| Folder | What is in it |
|---|---|
| `apps/studio-web` | The studio that people see |
| `services/*` | One folder for each service, each with a README that answers five questions |
| `libs/agent-spec` | The agent spec, the one contract for the whole platform |
| `libs/platform` | What all Java services share: sign-in, tenants, errors, storage, signatures |
| `contracts` | The API description of every service |
| `deploy` | Containers, Kubernetes (Helm), AWS (OpenTofu), Argo CD |
| `docs/building-agents.md` | How to make a good agent: plan, instructions, skills, company rules |
| `docs/workflows.md` | How to build a larger process from steps |
| `docs/real-models.md` | How to use Claude, GPT, Gemini, DeepSeek or another real model, also with keys of your customers |
| `docs/memory.md` | What an agent remembers, for how long, and who may see it |
| `docs/custom-agents.md` | Agents that run code, use a browser or are your own program |
| `docs/other-agents.md` | How to work with agents of other platforms (A2A) |
| `docs/knowledge.md` | Documents and whole websites that agents can search |
| `docs/connecting-apps.md` | How to connect Google, Microsoft 365, Slack, Notion and other apps |
| `docs/website-chat.md` | How to put an agent on your website |
| `docs/whatsapp.md` | How to put an agent in WhatsApp |
| `docs/company.md` | People, privacy, own AI keys and the spending limit |
| `docs/evaluation.md` | How to test an agent, measure its quality and compare versions |
| `docs/proof.md` | How to show that an agent is worth it: trials on past work, saved time and money, audit report |
| `docs/decisions` | Why things are the way they are |
| `docs/runbooks` | What to do when something breaks |
| `tests/e2e` | Tests of the whole running platform |
| `tests/simulators` | A model, a finance app and the other apps of a company, none of which needs an account |

## The promises, and where they are kept

| Promise | Where |
|---|---|
| A payment happens once, even if servers die or answers get lost | `tool-gateway` `ClaimService`, `EarlierTryRules` |
| An approval counts for exact values only | `agent-spec` `ActionFingerprint` |
| Text from outside can never raise the rights of an agent | `tool-gateway` `ToolPolicy`, which no model can talk to |
| One company never sees another one | Row rules in PostgreSQL, `protect_tenant_table` |
| A version that did not pass its tests cannot go live | `studio-api` `ReleaseRules`, and a signature that the runtime checks |
| A run goes on after a crash | `agent-runtime` `AgentRunWorkflow`, on Temporal |

`tests/e2e` checks each of them from the outside.

## Work on it

`make help` lists all commands. The most useful ones are `make test`, `make lint`, `make test-whole` and
`python3 tools/local.py restart tool-gateway` after a change in one service.

Read [docs/writing-code.md](docs/writing-code.md) before your first change. What is not built yet stands in
[docs/not-yet.md](docs/not-yet.md). How we keep it safe is in [SECURITY.md](SECURITY.md).
