# 5. Our own model gateway

**Decision.** A small service of ours talks to AI providers. Agents name a tier (fast, balanced, deep), not a model.

**Why.** Budgets, prices, a second provider and the rule that an untested model never answers for an agent are part of our
promise. A ready-made gateway would keep the money rules outside our tests. A new model is a change of settings, and each
agent moves to it only through its own release tests.

**What it costs.** When a provider changes its API, we change our client.
