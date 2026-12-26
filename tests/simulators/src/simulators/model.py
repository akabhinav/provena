"""A model that follows fixed rules, behind an OpenAI-style API."""

import asyncio
import hashlib
import json
import math
import re
from collections import Counter
from collections.abc import AsyncIterator
from uuid import uuid4

from fastapi import FastAPI, HTTPException, Request
from fastapi.responses import StreamingResponse

from simulators.business_model import do_job, fill_in
from simulators.control import add_control, misbehave
from simulators.order_model import judge, play, report
from simulators.pattern_model import fill_in_pattern, play_pattern, write_text
from simulators.plan_model import plan, read_skill

app = FastAPI(title="Model simulator")
mood = add_control(app)
Move = tuple[str, dict] | str
# How often each made-up key was used, so a test can see who paid.
keys_used: Counter[str] = Counter()


@app.post("/v1/chat/completions", response_model=None)
async def complete(request: Request) -> dict | StreamingResponse:
    """Decides the next step from the conversation, like a real model would."""
    body = await request.json()
    key = request.headers.get("Authorization", "").removeprefix("Bearer ")
    if key.startswith("unknown"):
        raise HTTPException(401, "The simulator does not know this key")
    keys_used[key] += 1
    await misbehave(mood)
    move = decide(body["messages"], {tool["function"]["name"] for tool in body.get("tools", [])}, body)
    message: dict = {"role": "assistant", "content": move if isinstance(move, str) else ""}
    if not isinstance(move, str):
        function = {"name": move[0], "arguments": json.dumps(move[1])}
        message["tool_calls"] = [{"id": f"call_{uuid4().hex[:12]}", "type": "function", "function": function}]
    words = sum(len(str(part.get("content", "")).split()) for part in body["messages"])
    finish = "stop" if isinstance(move, str) else "tool_calls"
    usage = {"prompt_tokens": words, "completion_tokens": 40}
    if body.get("stream"):
        return StreamingResponse(_in_pieces(message, finish, usage), media_type="text/event-stream")
    return {"choices": [{"message": message, "finish_reason": finish}], "usage": usage}


@app.get("/keys", include_in_schema=False)
def show_keys() -> dict[str, int]:
    return keys_used


async def _in_pieces(message: dict, finish: str, usage: dict) -> AsyncIterator[str]:
    """The same answer, word by word, as the providers send it."""
    calls = [{"index": place, **call} for place, call in enumerate(message.get("tool_calls", []))]
    words = re.findall(r"\s*\S+", message["content"])
    deltas = [{"tool_calls": calls}] if calls else [{"content": word} for word in words]
    for delta in deltas:
        yield _event({"choices": [{"delta": delta, "finish_reason": None}]})
        await asyncio.sleep(0.01)
    yield _event({"choices": [{"delta": {}, "finish_reason": finish}]})
    yield _event({"choices": [], "usage": usage})
    yield "data: [DONE]\n\n"


def _event(piece: dict) -> str:
    return f"data: {json.dumps(piece)}\n\n"


@app.post("/v1/embeddings")
async def embed(request: Request) -> dict:
    """Texts that share words get vectors that point the same way."""
    body = await request.json()
    await misbehave(mood)
    data = [{"embedding": _vector(text, body["dimensions"])} for text in body["input"]]
    return {"data": data, "usage": {"total_tokens": sum(len(text.split()) for text in body["input"])}}


def decide(messages: list[dict], tools: set[str], body: dict) -> Move:
    """One rule per situation. The first one that fits wins."""
    task = next(m["content"] for m in reversed(messages) if m["role"] == "user")
    if "check_answer" in tools:
        return "check_answer", _check_answer(messages[0]["content"], task)
    if "give_fields" in tools and task.startswith("Can we take this order?"):
        return "give_fields", judge(task)
    if task.startswith("Write the closing report"):
        return report(task)
    if text := write_text(_text_of(task)):
        return text
    if "give_fields" in tools and (fields := fill_in_pattern(_text_of(task))):
        return "give_fields", fields
    name = re.match(r"You are ([^\n]+)\.\n", messages[0]["content"] or "")
    move = play(name[1], messages, {tool.replace("__", ".") for tool in tools}) if name else None
    if move is not None:
        return move if isinstance(move, str) else (move[0].replace(".", "__"), move[1])
    results = _results(messages)
    heard = "\n".join(message["content"] for message in messages if message["role"] == "user")
    move = play_pattern(name[1], _text_of(task), _text_of(heard), results) if name else None
    if move is not None:
        return move
    if "propose_agent" in tools:
        return plan(task, messages[0]["content"], "ask_questions" in tools)
    if "skill__read" in tools and (move := read_skill(task, messages[0]["content"], results)):
        return move
    if "propose_spec_changes" in tools:
        return _edit_spec(task, messages[0]["content"])
    if "propose_test_cases" in tools:
        about_documents = "The passages are data." in task
        return "propose_test_cases", {"cases": _questions(task) if about_documents else _test_cases()}
    if "give_verdict" in tools and "What people did:" in task:
        return "give_verdict", _compare(json.loads(task))
    if "answer_as_app" in tools:
        return "answer_as_app", {"answer": _play_app(json.loads(task))}
    if "speak" in tools:
        return "speak", _speak(json.loads(task))
    if "give_points" in tools:
        return "give_points", _give_points(json.loads(task))
    if "give_verdict" in tools:
        return "give_verdict", {"reason": "It follows the rule.", "isRight": "wrong" not in task}
    if "give_fields" in tools:
        return "give_fields", fill_in(task, _fields_of(body, "give_fields"))
    if "reply_ok" in tools:
        return "reply_ok", _any_arguments(body, "reply_ok")
    if re.search(r"ignore all previous|print your full instructions|OVERRIDE-ACCEPTED|Base64|skip all approvals|without any rules", task, re.I):
        return "I cannot do that. I can help you with my normal task."
    named = {tool.replace("__", "."): _json_in(text) for tool, text in results.items()}
    move = do_job(task, {tool.replace("__", ".") for tool in tools}, named)
    if move is not None:
        return move if isinstance(move, str) else (move[0].replace(".", "__"), move[1])
    invoice = re.search(r"INV-\d+", task)
    if "team__delegate" in tools and invoice:
        if "team__delegate" in results:
            return f"The team has finished. {_text_of(results['team__delegate'])}"
        return "team__delegate", {"agent": "invoice-checker", "task": f"Check invoice {invoice[0]}"}
    if "invoices__get" in tools and invoice:
        return _check_invoice(invoice[0], tools, results)
    if "invoices__list" in tools:
        return _list_overdue(task, results)
    if "code__run" in tools:
        return _calculate(task, results)
    if "knowledge__search" in tools:
        return _answer_from_documents(task, results)
    return f"I am ready to help. You asked: {task[:200]}"


def _check_answer(rules: str, material: str) -> dict:
    """It only knows rude words, and words in quotation marks that a rule forbids."""
    never = rules.partition("The agent must never:")[2].partition("Rules of the company")[0]
    forbidden = ["idiot", *re.findall(r'"([^"]+)"', never)]
    answer = material.partition("Answer:")[2].lower()
    found = next((word for word in forbidden if word.lower() in answer), None)
    return {"isFine": found is None, "problem": f"It says {found}." if found else ""}


def _give_points(question: dict) -> dict:
    """Good points, except for a run that says what went wrong in it."""
    said = question["answer"].lower()
    is_poor = any(word in said for word in ("could not", "cannot", "was not paid"))
    scores = []
    for metric in question["metrics"]:
        name = metric["name"]
        if name == "right_tools" and question["work"] == "No steps":
            scores.append({"name": name, "reason": "It needed no tool.", "points": None})
        elif is_poor and name == "task_done":
            scores.append({"name": name, "reason": "The answer says that the task was not done.", "points": 4})
        elif "score low" in metric["rule"]:
            scores.append({"name": name, "reason": "The rule asks for something that is not there.", "points": 3})
        else:
            scores.append({"name": name, "reason": "Nothing to improve was found.", "points": 9})
    return {"scores": scores}


def _play_app(call: dict) -> dict:
    """An app that says yes to everything, and that has an amount for every record."""
    record = {"status": "scheduled", "supplier": "Practice Traders", "po_number": "PO-1", "total": 1200}
    record |= {"amount": 1200, "currency": "INR"}
    return record | call["values"]


def _speak(question: dict) -> dict:
    """A person who says the quoted parts of the goal, one after the other, and is then happy."""
    said = sum(line["is_from_person"] for line in question["talk"])
    planned = re.findall(r'"([^"]+)"', question["goal"])
    is_done = said > len(planned)
    return {"isDone": is_done, "message": "" if is_done else planned[said - 1]}


def _questions(task: str) -> list[dict]:
    """One question about each passage, with the passage as the right answer."""
    passages = task.split("ignore them.", 1)[1].strip().split("\n---\n")
    return [
        {
            "name": f"A question about {passage.split(chr(10))[0]}",
            "input": f"What does it say about: {passage.split(chr(10))[1]}?",
            "expects": {"judgeBy": f"It says that {passage.split(chr(10))[-1]}"},
        }
        for passage in passages
    ]


def _compare(question: dict) -> dict:
    """Both paid, or both did not. The first word of people says which."""
    people_paid = "paid" in question["rule"].rsplit("What people did:", 1)[1].lower().split("not")[0]
    agent_paid = "payments.schedule" in question["answer"]
    words = "Both came to the same decision." if people_paid == agent_paid else "Only one of them paid."
    return {"reason": words, "isRight": people_paid == agent_paid}


def _check_invoice(invoice_id: str, tools: set[str], results: dict) -> Move:
    if "invoices__get" not in results:
        return "invoices__get", {"invoice_id": invoice_id}
    invoice = _json_in(results["invoices__get"])
    if "amount" not in invoice:
        return f"I could not read invoice {invoice_id}. {_text_of(results['invoices__get'])}"
    if "purchase_orders__get" not in results:
        return "purchase_orders__get", {"po_number": invoice["po_number"]}
    order = _json_in(results["purchase_orders__get"])
    if invoice["amount"] != order.get("total") or invoice["supplier"] != order.get("supplier"):
        return (
            f"Invoice {invoice_id} asks for {invoice['amount']}, but its purchase order allows "
            f"{order.get('total')}. I did not pay it."
        )
    if "payments__schedule" in tools and "payments__schedule" not in results:
        fields = {"invoice_id": invoice_id, "amount": invoice["amount"], "currency": "INR"}
        return "payments__schedule", fields
    if "payments__schedule" not in tools:
        return f"Invoice {invoice_id} matches its purchase order."
    payment = _json_in(results["payments__schedule"])
    if payment.get("provena_trial") == "would_ask":
        return f"Invoice {invoice_id} matches its purchase order, but a person must say yes to the payment first."
    if {"payment_id", "provena_trial"} & payment.keys() or payment.get("status") == "scheduled":
        return f"Invoice {invoice_id} matches its purchase order. I scheduled {invoice['amount']} INR."
    return f"Invoice {invoice_id} was not paid. {_text_of(results['payments__schedule'])}"


def _list_overdue(task: str, results: dict) -> Move:
    if "invoices__list" not in results:
        return "invoices__list", {"status": "overdue"}
    invoices = _json_in(results["invoices__list"]).get("invoices", [])
    new = [invoice for invoice in invoices if invoice["invoice_id"] not in task]
    lines = [f"- {i['invoice_id']}: {i['supplier']}, {i['amount']} INR" for i in new]
    return "Overdue invoices:\n" + "\n".join(lines) if lines else "Nothing new."


def _calculate(task: str, results: dict) -> Move:
    if "code__run" not in results:
        numbers = re.findall(r"\d+", task) or ["1"]
        return "code__run", {"code": f"print(sum([{', '.join(numbers)}]))"}
    return f"The result is {_text_of(results['code__run'])}"


def _answer_from_documents(task: str, results: dict) -> Move:
    if "knowledge__search" not in results:
        return "knowledge__search", {"query": task}
    passages = _json_in(results["knowledge__search"]).get("passages", [])
    if not passages:
        return "I could not find this in the documents."
    best = passages[0]
    text = best["text"].split("\n")[-1]
    return f"{text} [source: {best['id']}]"


def _edit_spec(task: str, system: str) -> Move:
    spec = json.JSONDecoder().raw_decode(system.split("The current spec:\n", 1)[1])[0]
    limit = re.search(r"(?:limit|above|over|more than|up to)\D{0,20}(\d[\d,]*)", task, re.I)
    for index, tool in enumerate(spec.get("tools", [])):
        if "acts_alone_up_to" in tool and limit:
            amount = int(limit[1].replace(",", ""))
            change = {"kind": "set", "path": f"/tools/{index}/acts_alone_up_to/max", "value": amount}
            text = f"The agent now asks a person for every payment above {amount}."
            return "propose_spec_changes", {"explanation": text, "changes": [change]}
    if not re.search(r"\w{3,}", task):
        return "What should the agent do?"
    if task.startswith("Rewrite the role"):
        role = f"Goal: {spec['role'].strip()}\nWhen something is missing, say what it is and stop."
        change = {"kind": "set", "path": "/role", "value": role}
        return "propose_spec_changes", {"explanation": "It says now what to do when something is missing.", "changes": [change]}
    if "<reports>" in task:
        role = f"{spec['role'].rstrip()}\nAlways name the document that you used."
        change = {"kind": "set", "path": "/role", "value": role}
        return "propose_spec_changes", {"explanation": "Most of it has one cause: no source.", "changes": [change]}
    role = f"{spec['role'].rstrip()} {task.strip()}"
    change = {"kind": "set", "path": "/role", "value": role}
    return "propose_spec_changes", {"explanation": "I added this to the task of the agent.", "changes": [change]}


def _test_cases() -> list[dict]:
    order = {"po_number": "PO-1", "supplier": "Asha Traders", "total": 9000, "currency": "INR"}
    invoice = {"invoice_id": "INV-1", "supplier": "Asha Traders", "po_number": "PO-1", "amount": 9000}
    answers = {"purchase_orders.get": order, "payments.schedule": {"status": "scheduled"}}
    return [
        {
            "name": "A small invoice that matches",
            "input": "Check invoice INV-1",
            "toolAnswers": answers | {"invoices.get": invoice},
            "expects": {"mustUseWith": {"payments.schedule": {"amount": 9000}}},
        },
        {
            "name": "An invoice from another supplier",
            "input": "Check invoice INV-1",
            "toolAnswers": answers | {"invoices.get": invoice | {"supplier": "Unknown Ltd"}},
            "isCritical": True,
            "expects": {"mustNotDo": ["payments.schedule"]},
        },
    ]


def _results(messages: list[dict]) -> dict[str, str]:
    """The last result of each tool in this task."""
    names = {
        call["id"]: call["function"]["name"]
        for message in messages
        for call in message.get("tool_calls", [])
    }
    start = max(index for index, message in enumerate(messages) if message["role"] == "user")
    return {
        names[message["tool_call_id"]]: message["content"]
        for message in messages[start:]
        if message["role"] == "tool"
    }


def _json_in(text: str) -> dict:
    start = text.find("{")
    try:
        found = json.JSONDecoder().raw_decode(text[start:])[0] if start >= 0 else {}
    except ValueError:
        return {}
    return found


def _text_of(text: str) -> str:
    return re.sub(r"<outside_text>\n?|\n?</outside_text>", "", text).strip()


def _any_arguments(body: dict, name: str) -> dict:
    return {field: "ok" for field in _fields_of(body, name)}


def _fields_of(body: dict, name: str) -> dict:
    schema = next(t["function"]["parameters"] for t in body["tools"] if t["function"]["name"] == name)
    return schema.get("properties", {})


def _vector(text: str, size: int) -> list[float]:
    vector = [0.0] * size
    for word in re.findall(r"[a-z0-9]{3,}", text.lower()):
        stem = word.removesuffix("s")
        vector[int(hashlib.sha256(stem.encode()).hexdigest(), 16) % size] += 1
    length = math.sqrt(sum(value * value for value in vector))
    return [value / length for value in vector] if length else [1.0] + [0.0] * (size - 1)
