# Model gateway

**What does it do?** It sends questions to AI providers. It keeps budgets, counts tokens and money, and goes to a second
provider when the first one fails, but only to a model that the agent was tested with.

**How do I run it?** `make infra build start`, then `python3 tools/local.py restart model-gateway` after a change.
Port 8083. [Real models](../../docs/real-models.md) says how to use one.

**Where do I start reading?** `ModelCallService`, then `AskProviderService`. Models and prices are in `application.yml`.

**What does it depend on?** PostgreSQL (schema `models`), Valkey for the limits of each minute, and the providers.

**What do I do when it breaks?** "No tested model is available" means that all allowed models failed or have no key. The log
says which one failed and why. A provider that fails often is left alone for a short time.
