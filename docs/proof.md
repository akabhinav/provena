# Show that an agent is worth it

## Trial on past work

Before an agent touches real work, let it do old work again. Open the agent, then **Trials**, then **New trial**. Bring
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
