# What is not here yet

Honest gaps, so that nobody looks for something that does not exist.

**Not checked with the real thing.** Slack and real model providers are written from their documentation, and only the
simulators have answered so far. The Kubernetes and AWS files pass their checkers, but have not been applied to a real
account. gVisor and the sandbox machines need a first test there. A small load test (`make load`) answers 200 questions
at once in under 20 seconds on a laptop-sized machine, but real load has not been tried. No outside company has tried to
break in. All of this must happen before customers' money is at stake.

**The ten domains are proven with practice apps.** Every example passes its tests and does its work from start to end,
but against simulators in `tests/simulators`, with a simulated model. With a real app, an admin connects its API
description, and the names of its tools take the place of the practice ones in the example. The cases of each example
should then be replaced by real ones.

**The talk between agents is proven with a simulated model.** Its agents follow fixed scripts (`order_model.py`), so the
messages, limits, approvals and records are tested, but not how well a real model negotiates. That needs a real model and
real cases.

**Memory, votes and repeats are proven with a simulated model too.** Whether a real model saves the right things, or gets
better in a second round, needs real cases. The exchange with other platforms was tried with the official Python library of
the protocol in both directions, but not with an agent of a real partner.

**Not built.**

- Ready-made connections to well-known apps, such as an HR suite or a help desk. Any app with an OpenAPI or MCP address
  can be connected by hand.
- Voice.
- A custom agent cannot wait for the yes of a person. See [custom-agents.md](custom-agents.md).
- For agents of other platforms: files, streaming and push messages. See [other-agents.md](other-agents.md).
- A memory that finds other words with the same meaning. The search of an agent's memory compares words.
- A chat window for visitors of a public website.
- Answers that appear word by word. The studio shows each step as it happens.
- A store of earlier model answers to save money.
- Moving a customer from one cell to another.
- Text recognition for scanned PDFs, and following links of a website. A page is loaded only by its own address.
- A program that changes `SECRETS_MASTER_KEY` and locks all saved keys again.
- Bills for customers. Usage is counted, but nobody is charged.

**Yours to bring.** About 30 real invoice cases from a finance colleague before the first agent goes live. The cases
that come with the examples only show how a test works.
