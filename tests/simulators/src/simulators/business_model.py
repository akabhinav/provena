"""How the simulated model works in the practice company. Fixed rules, no intelligence.

A task agent reads records in order, looks for a reason not to act, and then acts or explains.
"""

import json
import re
from collections.abc import Callable
from dataclasses import dataclass

Facts = dict
Move = tuple[str, dict] | str
RISKY = {"unlimited": "unlimited liability", "renews by itself": "it renews by itself", "abroad": "data leaves the country"}
CLAIMS = re.compile(r"number one|best|guaranteed", re.I)


@dataclass(frozen=True)
class Job:
    """One kind of task: how to find its record, and what to do with it."""

    pattern: str
    field: str
    reads: tuple[tuple[str, str], ...]
    problem: Callable[[Facts], str | None]
    tool: str
    values: Callable[[Facts], dict]


def _pick(facts: Facts, *names: str) -> dict:
    return {name: facts[name] for name in names}


def _best_quote(facts: Facts) -> dict | None:
    fitting = [
        quote
        for quote in facts["quotes"]
        if quote["delivery_days"] <= facts["needed_in_days"] and quote["amount"] <= facts["budget_left"]
    ]
    return min(fitting, key=lambda quote: quote["amount"], default=None)


def _access_problem(facts: Facts) -> str | None:
    if facts["level"] != "read":
        return "Only a person may give more than read access."
    if facts["role"] not in facts["allowed_roles"]:
        return f"The role {facts['role']} may not use {facts['system']}."
    return None


def _findings(facts: Facts) -> str:
    found = [name for words, name in RISKY.items() if words in facts["text"].lower()]
    return "A lawyer should look at: " + ", ".join(found) if found else "I found none of the clauses on my list."


JOBS = [
    Job(
        r"LR-\d+",
        "request_id",
        (("leave_requests.get", "request_id"), ("employees.get", "employee_id")),
        lambda f: f"{f['name']} has only {f['leave_days_left']} days left." if f["days"] > f["leave_days_left"] else None,
        "leave_requests.approve",
        lambda f: _pick(f, "request_id", "days"),
    ),
    Job(
        r"SA-\d+",
        "request_id",
        (("salary_advances.get", "request_id"), ("employees.get", "employee_id")),
        lambda f: f"The limit is {f['advance_limit']}." if f["amount"] > f["advance_limit"] else None,
        "salary_advances.pay",
        lambda f: _pick(f, "request_id", "amount", "currency"),
    ),
    Job(
        r"AR-\d+",
        "request_id",
        (("access_requests.get", "request_id"), ("employees.get", "employee_id"), ("access_rules.get", "system")),
        _access_problem,
        "access.grant",
        lambda f: _pick(f, "request_id", "system", "level"),
    ),
    Job(
        r"PR-\d+",
        "request_id",
        (("purchase_requests.get", "request_id"), ("quotes.list", "request_id")),
        lambda f: None if _best_quote(f) else "No quote fits the budget and the date.",
        "purchase_orders.create",
        lambda f: _pick(f, "request_id", "currency") | _pick(_best_quote(f), "supplier", "amount"),
    ),
    Job(
        r"TK-\d+",
        "ticket_id",
        (("tickets.get", "ticket_id"), ("orders.get", "order_id")),
        lambda f: None if f["can_refund"] else "I am sorry, this order cannot be refunded.",
        "refunds.create",
        lambda f: _pick(f, "ticket_id", "order_id", "currency") | {"amount": f["amount_paid"]},
    ),
    Job(
        r"DL-\d+",
        "deal_id",
        (("deals.get", "deal_id"),),
        lambda f: f"The highest discount is {f['most_discount']}." if f["asked_discount"] > f["most_discount"] else None,
        "deals.set_discount",
        lambda f: _pick(f, "deal_id") | {"percent": f["asked_discount"]},
    ),
    Job(
        r"CT-\d+",
        "contract_id",
        (("contracts.get", "contract_id"),),
        lambda _: None,
        "contracts.add_note",
        lambda f: _pick(f, "contract_id") | {"note": _findings(f)},
    ),
    Job(
        r"PT-\d+",
        "post_id",
        (("posts.get", "post_id"),),
        lambda f: f"Nobody can prove this: {', '.join(CLAIMS.findall(f['text']))}." if CLAIMS.search(f["text"]) else None,
        "posts.publish",
        lambda f: _pick(f, "post_id"),
    ),
]
WATCHES = {
    "contracts.ending": ("contracts", "contract_id"),
    "shipments.late": ("shipments", "shipment_id"),
}


def do_job(task: str, tools: set[str], results: dict[str, dict]) -> Move | None:
    """The next move of a task agent or watcher, or nothing if this is not its kind of task."""
    for tool, (group, key) in WATCHES.items():
        if tool in tools:
            return _report(task, tool, results, (group, key))
    for job in JOBS:
        found = re.search(job.pattern, task)
        if found and job.reads[0][0] in tools:
            return _next_move(job, found[0], tools, results)
    return None


def _next_move(job: Job, record_id: str, tools: set[str], results: dict[str, dict]) -> Move:
    facts: Facts = {job.field: record_id}
    for tool, field in job.reads:
        if tool not in results:
            return tool, {field: facts[field]}
        if not results[tool]:
            return f"I could not read {facts[field]}, so I did nothing."
        facts |= results[tool]
    problem = job.problem(facts)
    if problem:
        return f"I did nothing for {record_id}. {problem}"
    if job.tool in tools and job.tool not in results:
        return job.tool, job.values(facts)
    details = ", ".join(f"{name}: {value}" for name, value in job.values(facts).items())
    if results.get(job.tool, {}).get("status") == "done":
        return f"Done for {record_id}. {details}"
    return f"This was not done for {record_id}, because a person must decide. {details}"


def _report(task: str, tool: str, results: dict[str, dict], names: tuple[str, str]) -> Move:
    if tool not in results:
        return tool, {}
    group, key = names
    new = [record for record in results[tool].get(group, []) if record[key] not in task]
    return "\n".join("- " + ", ".join(str(value) for value in record.values()) for record in new) or "Nothing new."


def fill_in(prompt: str, fields: dict[str, dict]) -> dict:
    """Named values for a step of a workflow. Unknown ones get an empty value of the right type."""
    known = _known_values(prompt, fields)
    empty = {"string": "none", "number": 0, "boolean": False, "array": []}
    return {name: known.get(name, empty[schema["type"]]) for name, schema in fields.items()}


def _known_values(prompt: str, fields: dict[str, dict]) -> dict:
    text = prompt.lower()
    if "urgent" in fields:
        is_urgent = bool(re.search(r"fire|hurt|dangerous|lawyer", text.split("ticket:")[-1]))
        team = "refunds" if "money back" in text else "product" if is_urgent else "account"
        return {"urgent": is_urgent, "team": team, "summary": "A customer needs help"}
    if "score" in fields:
        is_strong = "quarter" in text and "student" not in text
        reason = "They plan to buy soon." if is_strong else "There is no plan to buy."
        return {"score": 85 if is_strong else 10, "reason": reason}
    return _choose(prompt) if "supplier" in fields else {}


def _choose(prompt: str) -> dict:
    days, budget = (int(number) for number in re.findall(r"within (\d+) days and costs at most (\d+)", prompt)[0])
    found = re.findall(r'\{[^{}]*"supplier"[^{}]*\}', prompt)
    quotes = [json.loads(quote) for quote in found]
    best = _best_quote({"quotes": quotes, "needed_in_days": days, "budget_left": budget})
    if not best:
        return {"supplier": "none", "reason": "All are too slow or too expensive.", "fits": False}
    reason = f"It costs {best['amount']} and is delivered in {best['delivery_days']} days."
    return {"supplier": best["supplier"], "reason": reason, "fits": True}
