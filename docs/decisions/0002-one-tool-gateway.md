# 2. Every action passes one tool gateway

**Decision.** Agents never hold a key of an app and never call one. The tool gateway checks each call with plain Java
rules, adds the key, and sends it.

**Why.** A model can be tricked by a text that it reads. So the model may ask for anything, and something that no text can
talk to decides. Plain rules can be tested in milliseconds, and a reviewer can read them in one file.

**How a payment happens once.** Before a call goes out, the gateway saves a claim under the ID of the step. A second try
finds the claim. If the app accepts a repeat key, the gateway sends the same key again. If it is unclear whether an action
happened, nobody guesses: a person looks and says so.

**What it costs.** One more network hop for each action, and a service that must not be down.
