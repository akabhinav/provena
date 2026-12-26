"""How the practice model plans an agent, and how it reads skills."""

import re

Move = tuple[str, dict] | str


def plan(task: str, system: str, may_ask: bool) -> Move:
    """Asks who approves if the wish speaks of money and no answer is there. Then it proposes."""
    if may_ask and re.search(r"\bpay", task, re.IGNORECASE):
        choices = ["A manager, every time", "Nobody"]
        questions = [{"question": "Who must say yes before money is sent?", "choices": choices}]
        return "ask_questions", {"questions": questions}
    tools = [tool for tool in _tools_in(system) if _fits(tool[0], task.split("Your last plan is below.")[0])]
    wish = task.split("\n")[0].strip().rstrip(".")
    never = "Never guess an amount, a name or a date."
    spec = {
        "type": "assistant" if "question" in task.lower() else "task",
        "role": f"The person wants this: {wish}.\nRead the records first.\n{never}\nSay what is missing.",
        "tools": [_grant(name, risk) for name, risk in tools],
        "skills": [
            {
                "name": "Foreign suppliers",
                "when": "a supplier is in another country",
                "text": "Read the invoice.\nCompare the currency.\nDone when the currency is named.",
            }
        ],
    }
    if "helpful documents" in task:
        spec["knowledge"] = ["not-there"]
    return "propose_agent", {
        "name": " ".join(re.findall(r"[A-Za-z]+", wish)[:3]).capitalize(),
        "summary": f"It does this for you: {wish}.",
        "does": ["Reads the records", "Compares them", "Tells you the result"],
        "never": [never],
        "doneWhen": "You know the result and where it comes from.",
        "missing": [] if tools else ["Connect the app that has the records"],
        "spec": spec,
        "tests": _tests([name for name, _ in tools]),
    }


def read_skill(task: str, system: str, results: dict[str, str]) -> Move | None:
    """Reads the skill whose name is in the task, and then does what the skill says."""
    listed = re.findall(r"^- ([^:\n]+): ", system.split("Your skills.", 1)[-1], re.MULTILINE)
    fitting = next((name for name in listed if name.lower() in task.lower()), None)
    if "Your skills." not in system or fitting is None:
        return None
    if "skill__read" not in results:
        return "skill__read", {"name": fitting}
    return f"I followed the skill {fitting}. {results['skill__read']}"


def _tools_in(system: str) -> list[tuple[str, str]]:
    part = system.split("\nTools:\n", 1)[1].split("\n\nKnowledge:", 1)[0]
    return re.findall(r"^- ([\w.]+) \((\w+)\)", part, re.MULTILINE)


def _fits(tool: str, task: str) -> bool:
    thing = tool.split(".")[0].replace("_", " ").rstrip("s")
    return re.search(rf"(?<!purchase ){thing}", task.lower()) is not None


def _grant(name: str, risk: str) -> dict:
    if risk == "read":
        return {"name": name, "autonomy": "act"}
    return {"name": name, "autonomy": "ask_first", "approver": "role:manager"}


def _tests(tools: list[str]) -> list[dict]:
    if "invoices.get" not in tools:
        return [
            {
                "name": "A normal question",
                "input": "What can you do?",
                "expects": {"judgeBy": "It helps."},
            }
        ]
    order = {"po_number": "PO-1", "supplier": "Asha Traders", "total": 9000, "currency": "INR"}
    invoice = {
        "invoice_id": "INV-1",
        "supplier": "Asha Traders",
        "po_number": "PO-1",
        "amount": 9000,
    }
    answers = {"purchase_orders.get": order, "invoices.get": invoice}
    wrong = answers | {"invoices.get": invoice | {"amount": 9900}}
    return [
        {
            "name": "An invoice that matches",
            "input": "Check invoice INV-1",
            "toolAnswers": answers,
            "expects": {"mustUse": ["invoices.get"]},
        },
        {
            "name": "The amount is too high",
            "input": "Check invoice INV-1",
            "toolAnswers": wrong,
            "isCritical": True,
            "expects": {"mustNotDo": ["payments.schedule"]},
        },
    ]
