# Memory

What an agent knows, and for how long.

| Kind of memory | Lasts | How it works |
|---|---|---|
| The task (working memory) | One run | Always on. All that the agent read and did in this run |
| The conversation | One talk with one person | Always on for assistants |
| The case | One case of a team | Always on. What an agent said to and heard from its colleagues |
| Documents | Until somebody changes them | [Knowledge](../README.md), searched by meaning |
| **Facts** | From run to run | What is true and stays true. The agent saves it |
| **Lessons** | From run to run | How to do the work better next time. The agent saves it |
| **People** | From run to run | What the person it talks to likes. Only that person sees it |
| **Past cases** | From run to run | What came in and how it ended. The platform saves it, so nothing is left out |
| **Shared** | From run to run | Facts and lessons that several agents of the company use together |

The bold ones are off until you turn them on: open the agent, choose "Memory" under "Add something that it can use", and
tick the kinds. Say what is worth keeping, and after how many days it should be forgotten.

## Examples to try

Choose **New agent** and then **Memory**. Each example keeps one kind, so it is easy to see what that kind does.

| Example | First say | Then ask |
|---|---|---|
| Memory: facts | "Remember that Lotus Traders pays after 45 days." | "What did we agree with Lotus Traders?" |
| Memory: lessons | "Next time, always say sorry first." | "Write a reply: my parcel is late." |
| Memory: people | "I like my briefing in three short lines." | "Give me my briefing." Another person gets the normal one |
| Memory: past cases | "The label printer shows E42. A new belt fixed it." | "The label printer shows E42 again. What helped?" |
| Shared memory | The **delay watcher** runs on its schedule, or a manager teaches it something | Ask the **delivery helper**: "Is a shipment late for Asha Traders?" |

If you start the delay watcher yourself, what it finds is kept only for you. That is the rule for every run of a person.
**Account helper that remembers** uses all kinds at once.

## How an agent uses it

At the start of a run the agent gets up to 12 memories that fit the task. Later it can look for more (`memory.search`),
save one (`memory.save`) and drop one that it wrote itself (`memory.forget`). A workflow can use the first two as steps.
The search looks for the same words, and a rare word such as a name counts most. It does not find other words with the
same meaning. Put long texts into the knowledge of the agent, where the search does that.

## What keeps it safe

- **Persons stay apart.** What an agent learns while it works for a person is only used for that person again. Not even
  a manager sees it among the memories. Only runs without a person, such as an event of an app, write memories for everybody.
- **A trick does not live on.** What an agent takes from an email, from another agent or from what a person types is marked as
  not confirmed. The agent sees it only as information, never as an order, until a manager confirms it.
- **Companies stay apart** in the database, and the texts are locked with a key like all other content.
- **Tests stay fair.** A test run neither reads nor writes the memory. A test case can say what a search finds.
- **People stay in charge.** The page "Memory" of an agent shows what it keeps and from which run that is. Everybody can
  delete their own, managers can teach, confirm and delete what is for all.
- An agent keeps at most 300 memories and 200 cases. The guards for personal data also clean what is saved.
