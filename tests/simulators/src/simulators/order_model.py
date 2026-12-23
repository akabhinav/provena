"""How the simulated model plays the sixteen agents of a large customer order. Fixed rules, no intelligence.

Each agent is a short script. "yield" uses a tool or talks to a colleague and gives back the answer. The
numbers really travel in the messages: an agent knows only what its tools and its colleagues told it.
"""

import json
import re
from collections.abc import Callable, Generator

Call = tuple[str, dict]
Script = Generator[Call, str, str]
SKU = "GIFT-BOX"


class NobodyToAskError(Exception):
    """The agent works alone, so it has no colleague for its question."""


def play(name: str, messages: list[dict], tools: set[str]) -> Call | str | None:
    """The next move of one of these agents, or nothing if it is another agent."""
    script = AGENTS.get(name)
    if script is None:
        return None
    heard = "\n".join(message["content"] for message in messages if message["role"] == "user")
    answers = [message["content"] for message in messages if message["role"] == "tool"]
    playing = script(re.sub(r"</?outside_text>", "", heard), tools)
    try:
        move = next(playing)
        for answer in answers:
            move = playing.send(re.sub(r"</?outside_text>", "", answer).strip())
        return move
    except StopIteration as end:
        return end.value
    except NobodyToAskError as alone:
        return str(alone)
    except (KeyError, IndexError, TypeError, ValueError):
        # A tool failed, or nobody gave the numbers. An agent says so and does not guess.
        return "I could not read what I need for this, so I did nothing. A person must look at it."


def judge(prompt: str) -> dict:
    """Can we take this order? A yes needs the customer, the credit and the date."""
    needed = _number(r"within (\d+) days", prompt)
    arrives = _number(r"all can arrive in (\d+) days", prompt)
    if "is blocked" in prompt:
        return {"possible": False, "reason": "We may not sell to this customer."}
    if arrives is None:
        return {"possible": False, "reason": "Nobody could say when it arrives."}
    if arrives > needed:
        return {
            "possible": False,
            "reason": f"It would arrive in {arrives} days, but the customer needs it in {needed}.",
        }
    return {"possible": True, "reason": f"The customer is fine and all arrives in {arrives} of {needed} days."}


def report(prompt: str) -> str:
    done = re.search(r"Done: (.*?) Price:", prompt, re.S)
    price = re.search(r"Price: (.*?) Delivery:", prompt, re.S)
    delivery = re.search(r"Delivery: (.*)", prompt, re.S)
    actions = re.findall(r'"([a-z_.]+)"', done[1]) if done else []
    text = f"Agreed: {price[1] if price else ''}\nDone: {', '.join(actions) or 'nothing'}.\n{delivery[1] if delivery else ''}"
    return re.sub(r"</?outside_text>\n?", "", text)


def _number(pattern: str, text: str) -> int | None:
    """The newest number that fits. Later words count more than earlier ones."""
    found = re.findall(pattern, text)
    return int(found[-1]) if found else None


def _word(pattern: str, text: str) -> str:
    found = re.findall(pattern, text)
    return found[-1] if found else ""


def _record(text: str) -> dict:
    start = text.find("{")
    try:
        return json.JSONDecoder().raw_decode(text[start:])[0] if start >= 0 else {}
    except ValueError:
        return {}


def _was_done(text: str) -> bool:
    return _record(text).get("status") == "done"


def _task(heard: str) -> str:
    """Only what is asked now, without what was said earlier in the case."""
    return re.split(r"gives you this part of the work:|asks you this\.", heard)[-1]


def _ask(tools: set[str], agent: str, question: str) -> Call:
    if "team.ask" not in tools:
        raise NobodyToAskError(f"I need the {agent.replace('-', ' ')} for this, so my answer is not final.")
    return "team.ask", {"agent": agent, "question": question}


def _tell(tools: set[str], agent: str, message: str) -> Script:
    if "team.tell" in tools:
        yield "team.tell", {"agent": agent, "message": message}
    return ""


def _order_reader(heard: str, tools: set[str]) -> Script:
    request = _record((yield "order_requests.get", {"request_id": _word(r"BIG-\d+", heard)}))
    wishes = [
        sentence
        for sentence in ("our logo on the lid", "one delivery")
        if sentence in request.get("message", "").lower()
    ]
    if "our logo on the lid" in wishes:
        yield from _tell(
            tools, "contract-writer", "The customer wants its logo printed on the lid. It must stand in the terms."
        )
    return "Besides the numbers, the customer wants: " + " and ".join(wishes) + "."


def _customer_checker(heard: str, tools: set[str]) -> Script:
    record = _record((yield "customers.check", {"customer_id": _word(r"CU-\d+", _task(heard))}))
    if record.get("is_blocked") or not record.get("is_registered"):
        return "No. This customer is blocked, so we may not sell to it."
    yield from _tell(tools, "contract-writer", f"The full legal name of the customer is {record['legal_name']}.")
    return f"Yes. {record['legal_name']} is registered, and nothing speaks against it."


def _credit_checker(heard: str, tools: set[str]) -> Script:
    value = _number(r"about (\d+)", _task(heard)) or 0
    record = _record((yield "credit.get", {"customer_id": _word(r"CU-\d+", _task(heard))}))
    left = record["credit_limit"] - record["open_invoices"]
    if value <= left:
        return f"No advance is needed. {left} INR of the credit are free."
    yield from _tell(
        tools,
        "price-negotiator",
        "This customer must pay 30 percent in advance, because the order is above its credit.",
    )
    return f"Only {left} INR of the credit are free, so we need 30 percent in advance."


def _delivery_planner(heard: str, tools: set[str]) -> Script:
    task = _task(heard)
    if "ook the transport" in task:
        leaves = _number(r"ready in (\d+) days", heard)
        values = {"request_id": _word(r"BIG-\d+", task), "ship_to": "Pune", "leaves_in_days": leaves or 0}
        booked = yield "shipments.book", values
        return (
            f"The transport leaves in {leaves} days."
            if _was_done(booked)
            else "The transport is not booked, because a person must decide."
        )
    known = _number(r"all can arrive in (\d+) days", heard)
    if known and "In how many days does" in task:
        return f"As I worked out before, all can arrive in {known} days."
    route = _record((yield "routes.get", {"ship_to": "Pune"}))
    pieces = _number(r"(\d+) pieces", task)
    if not pieces:
        return f"The way to Pune takes {route['days']} days."
    ready = _number(
        r"ready in (\d+) days", (yield _ask(tools, "stock-planner", f"When are {pieces} pieces of {SKU} ready?"))
    )
    if ready is None:
        return "I cannot name a day, because nobody knows when the goods are ready."
    return f"The goods are ready in {ready} days and the way takes {route['days']}, so all can arrive in {ready + route['days']} days."


def _stock_planner(heard: str, tools: set[str]) -> Script:
    pieces = _number(r"When are (\d+) pieces", _task(heard)) or 0
    free = _record((yield "stock.get", {"sku": SKU}))["free"]
    missing = pieces - free
    if missing <= 0:
        return f"{free} pieces are free, so all are ready in 0 days."
    made = yield _ask(
        tools, "production-planner", f"{missing} pieces of {SKU} are missing. In how many days can you make them?"
    )
    days = _number(r"made in (\d+) days", made)
    return (
        f"{free} pieces are free and {missing} are missing. All are ready in {days} days."
        if days
        else f"{missing} pieces are missing. {made}"
    )


def _production_planner(heard: str, tools: set[str]) -> Script:
    task = _task(heard)
    if "chedule" in task:
        missing = (
            _number(r"(\d+) pieces of GIFT-BOX are missing", heard) or _number(r"Schedule (\d+) pieces", task) or 0
        )
        start = _number(r"here in (\d+) days", heard) or 0
        values = {"request_id": _word(r"BIG-\d+", task), "sku": SKU, "quantity": missing, "start_in_days": start}
        planned = yield "production.schedule", values
        return (
            f"{missing} pieces are on the plan. We start in {start} days."
            if _was_done(planned)
            else "Nothing is on the plan, because a person must decide."
        )
    missing = _number(r"(\d+) pieces", task) or 0
    per_day = _record((yield "capacity.get", {"sku": SKU}))["per_day"]
    answer = yield _ask(tools, "material-buyer", f"When can the material for {missing} pieces of {SKU} be here?")
    material = _number(r"here in (\d+) days", answer)
    if material is None:
        return f"I cannot plan yet. {answer}"
    work = -(-missing // per_day)
    return f"We make {per_day} a day, so {missing} pieces take {work} days after the material comes. All are made in {material + work} days."


def _material_buyer(heard: str, tools: set[str]) -> Script:
    task = _task(heard)
    quotes = _record((yield "materials.quotes", {"sku": SKU}))["quotes"]
    best = min((quote for quote in quotes if quote["delivery_days"] <= 10), key=lambda quote: quote["unit_amount"])
    if "Order the material" in task:
        pieces = _number(r"material for (\d+) pieces", heard) or 0
        amount = pieces * best["unit_amount"]
        values = {
            "request_id": _word(r"BIG-\d+", task),
            "sku": SKU,
            "supplier": best["supplier"],
            "amount": amount,
            "currency": "INR",
        }
        ordered = yield "materials.order", values
        return (
            f"The material for {pieces} pieces is ordered from {best['supplier']} for {amount} INR."
            if _was_done(ordered)
            else "Nothing is ordered, because a person must decide."
        )
    yield from _tell(
        tools,
        "cost-accountant",
        f"The material for this order costs {best['unit_amount']} INR for each piece, not the usual price.",
    )
    return f"{best['supplier']} is the cheapest that is quick enough: {best['unit_amount']} INR for each piece, and it is here in {best['delivery_days']} days."


def _cost_accountant(heard: str, _tools: set[str]) -> Script:
    costs = _record((yield "costs.get", {"sku": SKU}))
    material = _number(r"material for this order costs (\d+) INR", heard) or costs["usual_material"]
    total = material + costs["work"] + costs["overhead"]
    return f"One piece costs us {total} INR: {material} for material, {costs['work']} for work and {costs['overhead']} for the rest."


def _price_negotiator(heard: str, tools: set[str]) -> Script:
    task = _task(heard)
    if "agreed price" in task:
        agreed = re.findall(r"The offer is .*?INR(?:\.|, with \d+ percent in advance\.)", heard)
        return f"This is agreed. {agreed[-1]}" if agreed else "Nothing is agreed yet."
    pieces, wish = _number(r"(\d+) pieces", task) or 0, _number(r"(\d+) percent off", task) or 0
    advance = "30 percent in advance" if "30 percent in advance" in heard else ""
    answer = yield _ask(
        tools, "margin-guard", f"May we give {wish} percent on {SKU}? The customer takes {pieces} pieces."
    )
    if not answer.startswith("Yes"):
        wish = _number(r"at most (\d+) percent", answer) or 0
        reason = f" The customer pays {advance}." if advance else ""
        answer = yield _ask(tools, "margin-guard", f"Then I offer {wish} percent. Is that fine?{reason}")
    price = _number(r"price is (\d+) INR", answer)
    if not answer.startswith("Yes") or price is None:
        return f"There is no price yet. {answer}"
    offer = f"The offer is {wish} percent off: {price} INR for each piece, and the total is {price * pieces} INR"
    return f"{offer}, with {advance}." if advance else f"{offer}. No advance is needed."


def _margin_guard(heard: str, tools: set[str]) -> Script:
    asked = _number(r"(?:give|offer) (\d+) percent", _task(heard)) or 0
    rules = _record((yield "price_rules.get", {"sku": SKU}))
    cost = _number(r"costs us (\d+) INR", heard)
    if cost is None:
        cost = (
            _number(
                r"costs us (\d+) INR",
                (yield _ask(tools, "cost-accountant", f"What does one {SKU} cost us in this order?")),
            )
            or 0
        )
    lowest = rules["lowest_margin_percent"]

    def margin(percent: int) -> float:
        price = rules["list_price"] * (100 - percent) / 100
        return (price - cost) * 100 / price

    price = rules["list_price"] * (100 - asked) // 100
    if margin(asked) >= lowest:
        return f"Yes. The price is {price} INR, and the margin is {margin(asked):.1f} percent."
    best = next((percent for percent in range(asked, 0, -1) if margin(percent) >= lowest), 0)
    return f"No. The margin would be {margin(asked):.1f} percent, and {lowest} is the lowest. We can give at most {best} percent."


def _contract_writer(heard: str, tools: set[str]) -> Script:
    name = _word(r"full legal name of the customer is ([^.\n]+)\.", heard) or _word(
        r" for ([A-Z][\w ]+?)\.", _task(heard)
    )
    terms = [f"{name} buys {_number(r'(\d+) pieces', _task(heard))} pieces of {SKU}."]
    price, days = _number(r"(\d+) INR for each piece", heard), _number(r"all can arrive in (\d+) days", heard)
    terms += [f"Each piece costs {price} INR."] if price else []
    terms += [f"All arrive within {days} days."] if days else []
    terms += ["The logo of the customer is printed on the lid."] if "logo" in heard else []
    terms += ["The customer pays 30 percent in advance."] if "30 percent in advance" in _task(heard) else []
    for _ in range(3):
        answer = yield _ask(tools, "contract-reviewer", f"Please check these terms: {' '.join(terms)}")
        if answer.startswith("Yes"):
            return "\n".join(f"{at}. {term}" for at, term in enumerate(terms, 1))
        missing = re.findall(r'"([^"]+)"', answer)
        if not missing:
            break
        terms += missing
    return "The terms are not final. A person must look at them."


def _contract_reviewer(heard: str, _tools: set[str]) -> Script:
    rules = _record((yield "contract_rules.get", {"kind": "large-order"}))["rules"]
    missing = [rule for rule in rules if rule not in _task(heard)]
    if not missing:
        return "Yes. These terms follow all our rules."
    return "No. Please add: " + " ".join(f'"{rule}"' for rule in missing)


def _order_desk(heard: str, tools: set[str]) -> Script:
    number = _word(r"BIG-\d+", _task(heard))
    agreed = _number(
        r"(\d+) INR for each piece", (yield _ask(tools, "price-negotiator", f"What is the agreed price for {number}?"))
    )
    if agreed is None or agreed != _number(r"(\d+) INR for each piece", _task(heard)):
        return f"I did not confirm {number}, because the price is not clear."
    quantity = _record((yield "order_requests.get", {"request_id": number}))["quantity"]
    values = {"request_id": number, "quantity": quantity, "unit_price": agreed, "currency": "INR"}
    if _was_done((yield "orders.confirm", values)):
        return f"{number} is confirmed: {quantity} pieces at {agreed} INR."
    return f"{number} is not confirmed, because a person must decide."


def _invoice_maker(heard: str, tools: set[str]) -> Script:
    task = _task(heard)
    share, total = _number(r"(\d+) percent in advance", task), _number(r"total is (\d+) INR", task)
    if not share or not total:
        return "No advance was agreed, so I made no invoice."
    amount = total * share // 100
    state = _word(r"in ([A-Z]\w+)\.", task)
    tax = _number(
        r"tax is (\d+) INR", (yield _ask(tools, "tax-adviser", f"What is the tax on {amount} INR in {state}?"))
    )
    if tax is None:
        return "I made no invoice, because the tax is not clear."
    values = {"request_id": _word(r"BIG-\d+", task), "amount": amount, "tax": tax, "currency": "INR"}
    if _was_done((yield "advance_invoices.create", values)):
        return f"The invoice for the advance is made: {amount} INR and {tax} INR tax."
    return "The invoice is not made, because a person must decide."


def _tax_adviser(heard: str, _tools: set[str]) -> Script:
    amount, state = re.findall(r"tax on (\d+) INR in (\w+)", _task(heard))[-1]
    rule = _record((yield "tax_rules.get", {"state": state}))
    if "tax_percent" not in rule:
        return f"I have no rule for {state}. A person must look."
    return f"It is {rule['tax_percent']} percent, so the tax is {int(amount) * rule['tax_percent'] // 100} INR."


def _customer_writer(heard: str, tools: set[str]) -> Script:
    task = _task(heard)
    to, number = _word(r"[\w.]+@[\w.]+\w", task), _word(r"BIG-\d+", task)
    if "cannot take" in task:
        text = f"Thank you for your request {number}. I am sorry, we cannot take this order. We would be glad to hear from you again."
    else:
        days = _number(
            r"arrive in (\d+) days", (yield _ask(tools, "delivery-planner", f"In how many days does {number} arrive?"))
        )
        text = f"Thank you for your order {number}. We start now, and it arrives in {days} days."
    sent = yield "messages.send", {"to": to, "text": text}
    return "The customer has our answer." if _was_done(sent) else "The answer to the customer waits for a person."


AGENTS: dict[str, Callable[[str, set[str]], Script]] = {
    "Order reader": _order_reader,
    "Customer checker": _customer_checker,
    "Credit checker": _credit_checker,
    "Delivery planner": _delivery_planner,
    "Stock planner": _stock_planner,
    "Production planner": _production_planner,
    "Material buyer": _material_buyer,
    "Cost accountant": _cost_accountant,
    "Price negotiator": _price_negotiator,
    "Margin guard": _margin_guard,
    "Contract writer": _contract_writer,
    "Contract reviewer": _contract_reviewer,
    "Order desk": _order_desk,
    "Invoice maker": _invoice_maker,
    "Tax adviser": _tax_adviser,
    "Customer writer": _customer_writer,
}
