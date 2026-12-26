# People, privacy and money

The **Company** page is for admins.

## People

Invite a colleague by email and choose the roles. The mail comes from the sign-in server, and the person chooses a
password there. An admin can change roles or block somebody, and a blocked person is signed out at once. The last active
admin cannot be removed.

A company that signs in through its own directory (single sign-on) manages its people there. Then this page only shows them.

## How long runs are kept

Runs are kept for ever until you choose a time, from 30 days to 5 years. Older runs are deleted within hours, with what
people asked, what the agent read, its answers, thumbs, reviews and approvals, and the answers of apps that the tool
gateway keeps. This cannot be undone.

What stays: the log of who did what, and the numbers of tokens and money. Neither holds the content of a run. What an agent
remembers has its own end, see [memory.md](memory.md). Copies in the file storage of the cloud disappear 30 days later, and
backups of the database follow their own schedule.

## Erase one person

Block the person first, then choose **Erase this person**. It deletes the account, the name, all runs that this person
started, and what agents remember about this person. The log keeps an ID that leads to nobody any more. The Privacy page
lists each case with its time, as your proof.

It does not search for the name in documents or in the runs of other people. Look there yourself.

## Your own AI keys

Use your own account at Anthropic, OpenAI, Google or Sarvam. [Real models](real-models.md) says what changes then.

## Spending limit

Choose how much money the models may cost in a month, and at which share of it you want to hear about it. Admins get one
message when the limit is close and one when it is reached (add an address with the role `admin` under **Messages**). At the
limit every agent and every test stops, until you raise it or a new month begins (UTC).

The price of an answer is known only when it is written, so the last calls may go a little over the limit. Prices and
exchange rates are settings of the model gateway, so check them when you change a model.
