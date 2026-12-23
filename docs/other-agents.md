# Agents of other platforms

Provena speaks the open [Agent2Agent protocol](https://a2a-protocol.org) (A2A), as a caller and as the one that is called.

## Our agents ask another agent

1. **Tools**, **Connect an app**, kind "Agent of another platform (A2A)". Give the address where its card is, and the
   secret that you got from the other side.
2. Load the tools. There are two: `name.ask` gives it a task, and `name.check` looks how far a task is.
3. Give them to an agent, or use them in a step of a workflow.

It is a tool like any other. So the gateway checks every call, a person can approve it, and the answer counts as text from
outside. We wait 12 seconds for the answer. After that the step gets `state` "working" and a `task_id` for `name.check`.
Our secret only goes to the host that you typed in, whatever the card says.

## Another agent asks ours

1. Open the agent, **Channels**, kind "Agent of another platform (A2A)".
2. Give the other side the address and the secret. The card is at `<address>/.well-known/agent-card.json`.

Everybody who knows the address can read the card, and it holds only the name that you gave the channel. A task needs the
secret. It starts a normal run: with the limits, approvals and records of the agent, and what the other side wrote is
information and not an order. The same message twice starts one run. A task of one channel cannot be read through another.

## What works

- Version 1.0 and 0.3 as a caller, version 1.0 when we are called, over JSON-RPC.
- Texts. Files, streaming, push messages and stopping a task are not there yet.
- An agent that asks something back does not get an answer by itself. Our agent sees the question and can ask again with
  the `task_id`.
