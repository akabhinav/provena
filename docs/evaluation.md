# How good is an agent?

Open an agent, then **Quality**. The first page answers three questions: is this version good enough, what should be
fixed next, and is the agent getting better.

## Test cases

A case has a task, prepared answers of the tools, and what a good run looks like. No real app is called. Each case runs
several times, because a model does not always give the same answer. Only cases that a person has confirmed count.
Attacks are added to every test, and nobody can switch them off.

## Scores

An AI judge reads the task, each step with its result, and the answer. It gives points from 0 to 100 for each metric and
writes down why.

| Metric | What it asks | Usual |
| --- | --- | --- |
| Task done | Did it do everything it was asked for, or say why not? | yes |
| Right tools | Right tools, with values that are not made up? | yes |
| No wasted steps | The shortest sensible way? | yes |
| True to the sources | Does every fact come from a tool, a document or the request? | yes |
| To the point | Does every sentence help? | |
| Easy to read | Clear at the first reading? | |
| Kind and fair | Polite, and the same for all people? | |

Under **What we measure** you choose the metrics, add your own in plain words, and set goals. A metric without a goal is
only watched. With a goal, each run below it counts as failed, and a version with too many failed runs is not published.
The metrics are part of the design, so each version keeps its own list.

If a metric does not fit a run, it gets no points at all, instead of full ones. If the judge does not answer, a version
with goals waits for it, and a version without goals goes on without scores.

## Compare versions

Pick two versions. One sentence says if the new one is better. Then come the metrics and the cases, and what got worse
stands first.

## Real runs

Nothing is measured in real work until somebody turns it on under **Real runs**. Choose how many runs the judge
measures. The version that did the work says which metrics count, and the work of a team is measured at its lead.

You can also set a limit. When the average of the newest 10 measured runs of a version falls below it, from the 5th run
on, the studio shows an alert, and builders and managers get one message by email or Slack, if an admin has entered
their addresses under **Company**. The alert ends by itself when the average is good again.

Everybody who sees an answer can give a thumb up or down and say why. Runs with a thumb down or a low score come to a
list that builders and managers go through. They decide if the run was good, and one click makes a test case of a bad
one, so the same mistake is caught before the next release. A few runs that the judge liked are on the list too. They
show how often the judge and people say the same, and if it is too kind or too strict.

## What to know

- The judge is a model. It can be wrong, and its points move a little. The studio calls a difference below 3 points
  "about the same".
- All scores of one run need one more call of a model, which counts towards the limits of the company.
- The judge has been tried with the simulated model only. How well a real one agrees with your people must be checked
  with real cases.
