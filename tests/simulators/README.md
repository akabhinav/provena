# Simulators

**What does it do?** It plays two outside systems: an AI model with an OpenAI-style API, and a small finance app with
invoices, purchase orders and payments. The model follows fixed rules. It proves that the platform works, not that a real
model is clever.

**How do I run it?** `make services` starts both. Alone: `uv run uvicorn simulators.model:app --port 9100` and
`uv run uvicorn simulators.finance:app --port 9200`.

**Where do I start reading?** `model.py`, function `decide`.

**What does it depend on?** Nothing.

**What do I do when it breaks?** Send `POST /control` to see and change how it misbehaves (`{"fail": 2}` lets the next two
calls fail, `{"slow": 5}` makes each call wait).
