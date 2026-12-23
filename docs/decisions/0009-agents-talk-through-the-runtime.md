# 9. Agents talk through the runtime

**Decision.** Agents of one case can ask and tell each other things. Each message goes through the runtime, which checks
the list of allowed partners in the signed spec of the lead, and saves it. A question starts a short run of the colleague.

**Why.** With only a lead that hands out work, every fact must pass the lead, and two agents cannot settle something between
them, such as a price. An open channel between agents would solve that, but then nobody can say who told whom what, or stop it.

**What follows from it.** The colleague that answers belongs to the same lead. The tool gateway therefore gives it the same
lent tools as always, and knows nothing about messages. The words of another agent count as text from outside, because that
agent may have read a trick. So an action after a message needs a person, unless records of an app confirm its values.

**What it costs.** Each question is a run, with its own model calls. The limits of a case are in `TalkRules`.
