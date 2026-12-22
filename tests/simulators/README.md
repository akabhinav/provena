# Simulators

**What does it do?** It plays three outside systems: an AI model with an OpenAI-style API, a small finance app with
invoices, purchase orders and payments, and a business app with the records of HR, payroll, IT, procurement, support,
sales, legal, marketing and operations. The model follows fixed rules. It proves that the platform works, not that a real
model is clever.

**How do I run it?** `make start` starts all three. Alone: `uv run uvicorn simulators.model:app --port 9100`,
`simulators.finance:app` on 9200 and `simulators.business:app` on 9300.

**Where do I start reading?** `model.py`, function `decide`. The records and tools of the business app are plain data in
`business_data.py`.

**What does it depend on?** Nothing.

**What do I do when it breaks?** Send `POST /control` to see and change how it misbehaves (`{"fail": 2}` lets the next two
calls fail, `{"slow": 5}` makes each call wait).
