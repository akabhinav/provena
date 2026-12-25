# Show that an agent is worth it

## Trial on past work

Before an agent touches real work, let it do old work again. Open the agent, then **Quality**, **Past work** and **New trial**. Bring
a CSV file or paste rows from a spreadsheet. One column says what came in, another one what people did. A trial takes up
to 100 cases and uses the live version, so publish one first. It can be in "suggest" mode.

For each case you see:

- what people did and what the agent would have done, next to each other,
- every action, with its values, and if the agent could do it alone or had to ask a person first,
- if both came to the same decision. An AI judge compares them. You have the last word: say who was right.

**What a trial changes: nothing.** The agent reads your real apps through their usual tools. When it wants to change
something, the tool gateway checks the action against the same rules as in real work, writes down the result and tells the
agent to go on. The app is never called. A trial also saves no memories and sends no approval cards. It does not count in
Monitor, but it costs model tokens, and those count towards the token limits of the company. Real work goes first in the
queue.

**What it cannot show.**

- The apps are read as they are today. If an invoice was paid since then, the agent sees a paid invoice.
- An action that was only written down has no real result. A step that needs one, such as the number of a new ticket, does
  not get it.
- The limit for one day is not counted, as a trial puts many days into a few minutes.
- What a browser agent or your own program does in its sandbox is not listed as an action.
- The judge is a model and can be wrong. Check the cases that matter.

## Time and money saved

**Value** shows what each agent saved in the last 7, 30 or 90 days. A manager or an admin first says how the same work
goes by hand: the minutes for one case, the minutes to decide one approval, and what an hour costs. Until then the page
shows no savings for this agent, because a guess by us would prove nothing.

- Time saved = finished cases x minutes by hand - approvals x minutes for one approval
- Money saved = time saved x cost of an hour - cost of the models

A case that failed or was stopped saves nothing, but its models still cost money. The work of a team counts once, for the
agent that leads it. Tests and trials do not count. The page does not know what Provena itself, the servers or the
building of the agent cost, and it cannot see if a finished case was done well. The audit log keeps every change of the
numbers.

## Report for auditors

An admin opens **Company**, then **Report for auditors**, and picks the days. The report shows the agents that are live
today, every decision of a person, every action in an app and if a person or the limits allowed it, and every change to
agents, tools and settings. Print it, save it as a PDF, or download the parts as CSV files.

- "Live agents" is always the state of today. How it was on an older day follows from the changes.
- Reading an app is not in the report. It is in the steps of each run.
- What a browser agent or your own program does in its sandbox is not in the list of actions.
- The report is made from the audit log of each service. It is not signed, and it is no certificate.
