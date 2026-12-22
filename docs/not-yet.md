# What is not here yet

Honest gaps, so that nobody looks for something that does not exist.

**Not checked with the real thing.** Slack and real model providers are written from their documentation, and only the
simulators have answered so far. The Kubernetes and AWS files pass their checkers, but have not been applied to a real
account. gVisor and the sandbox machines need a first test there. A small load test (`make load`) answers 200 questions
at once in under 20 seconds on a laptop-sized machine, but real load has not been tried. No outside company has tried to
break in. All of this must happen before customers' money is at stake.

**Not built.**

- Voice, and agents of other platforms as team members (A2A).
- A chat window for visitors of a public website.
- Answers that appear word by word. The studio shows each step as it happens.
- A store of earlier model answers to save money.
- Moving a customer from one cell to another.
- Text recognition for scanned PDFs, and following links of a website. A page is loaded only by its own address.
- Bills for customers. Usage is counted, but nobody is charged.

**Yours to bring.** About 30 real invoice cases from a finance colleague before the first agent goes live. The cases
that come with the examples only show how a test works.
