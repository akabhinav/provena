"""How the simulated model plays the examples of single patterns. Fixed rules, no intelligence."""

import re

from simulators.memory_model import Heard, play_memory

Move = tuple[str, dict] | str
NOTHING = "(nothing yet)"


def write_text(task: str) -> str | None:
    """Forgets the facts at first, and puts them in when the checker asks for them."""
    if task.startswith("Write one sentence for a buyer"):
        return f"Please order {task.split('soon: ')[-1]} today."
    if not task.startswith("Write a short text for a shop"):
        return None
    product, facts = re.findall(r"about (.*?)\. These facts must be in it: (.*)", task)[0]
    is_first = NOTHING in task.split("wants changed:")[-1]
    return f"Look at {product}." if is_first else f"Look at {product}, {facts}."


def fill_in_pattern(task: str) -> dict | None:
    if task.startswith("Check this text for a shop"):
        facts, text = re.findall(r"Facts: (.*)\nText: (.*)", task)[0]
        if "heal" in facts:
            return {"good": False, "advice": "A text for a shop may not promise to heal."}
        return {"good": facts in text, "advice": f"Say that it is {facts}."}
    if task.startswith("The agent of a carrier answered"):
        number, price = re.search(r"C-\d+", task), re.search(r"(\d+) INR", task)
        return {"pickup": number[0] if number else "none", "price": int(price[1]) if price else 0}
    return None


def play_pattern(name: str, task: str, heard: str, results: dict[str, str]) -> Move | None:
    """The next move of one of these agents, or nothing if it is another agent."""
    if name in JUDGES:
        return _vote(name, task)
    if name.startswith("Sales analyst"):
        return _analyse(task, results)
    if name.startswith("Tracking page checker"):
        return _track(task, results)
    return play_memory(name, Heard(task, heard, results))


JUDGES = {
    "Cost judge": (
        r"price is (\d+) INR, and we usually pay (\d+)",
        lambda price, usual: price <= usual,
    ),
    "Delivery judge": (
        r"arrives in (\d+) days, and we need it in (\d+)",
        lambda days, needed: days <= needed,
    ),
    "Risk judge": (r"()(\d+) customers can speak", lambda _nothing, customers: customers >= 2),
}


def _vote(name: str, task: str) -> str:
    pattern, is_good = JUDGES[name]
    found = re.search(pattern, task)
    if not found:
        return "no\nI do not know the numbers."
    numbers = [int(number or 0) for number in found.groups()]
    known = " and ".join(number for number in found.groups() if number)
    return f"{'yes' if is_good(*numbers) else 'no'}\nI looked at {known}."


PROGRAM = """import io, pandas
table = pandas.read_csv(io.StringIO({table!r}))
print("average", round(table["sales"].mean(), 1))
print("best", table.loc[table["sales"].idxmax(), "month"])
"""


def _analyse(task: str, results: dict[str, str]) -> Move:
    if "code__run" not in results:
        table = task[task.index("month,sales") :] if "month,sales" in task else "month,sales"
        return "code__run", {"code": PROGRAM.format(table=table)}
    found = re.search(r"average ([\d.]+)\W+(?:n)?best (\w+)", results["code__run"])
    if not found:
        return f"The program did not work. {results['code__run']}"
    return f"The average is {found[1]}, and the best month was {found[2]}."


def _track(task: str, results: dict[str, str]) -> Move:
    number = re.search(r"SH-\d+", task)
    if not number:
        return "Which shipment do you mean?"
    if "browser__run" not in results:
        page = re.search(r"http\S+", task)
        steps = [
            {"open": page[0] if page else "http://localhost:9300/tracking"},
            {"fill": "Shipment number", "with": number[0]},
            {"click": "Track"},
            {"read": True},
        ]
        return "browser__run", {"steps": steps}
    shown = re.search(rf"({number[0]} (?:is|was)[^\\\"]*)", results["browser__run"])
    return (
        f"The page says: {shown[1]}" if shown else f"I could not find it. {results['browser__run']}"
    )
