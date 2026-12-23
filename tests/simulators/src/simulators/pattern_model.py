"""How the simulated model plays the examples of single patterns. Fixed rules, no intelligence."""

import json
import re

Move = tuple[str, dict] | str
NOTHING = "(nothing yet)"


def write_again(task: str) -> str | None:
    """Forgets the facts at first, and puts them in when the checker asks for them."""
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
    return _remember(task, heard, results) if name.startswith("Account helper") else None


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


def _remember(task: str, heard: str, results: dict[str, str]) -> Move:
    if task.startswith(("Remember", "I like")):
        if "memory__save" in results:
            is_saved = "Saved" in results["memory__save"]
            return (
                "I will remember that."
                if is_saved
                else f"I cannot keep that. {results['memory__save']}"
            )
        kind = "people" if task.startswith("I like") else "facts"
        return "memory__save", {"kind": kind, "text": re.sub(r"^Remember (that )?", "", task)}
    if fitting := _about(task, re.findall(r"^- \((?!cases)\w+\) (.*)", heard, re.MULTILINE)):
        return "I remember this: " + " ".join(fitting)
    if "memory__search" not in results:
        return "memory__search", {"query": task}
    found = _about(task, _memories_in(results["memory__search"]))
    return "I remember this: " + " ".join(found) if found else "I do not know that yet."


def _about(task: str, memories: list[str]) -> list[str]:
    return [text for text in memories if _words(text) & _words(task)]


def _memories_in(text: str) -> list[str]:
    start = text.find("{")
    found = json.JSONDecoder().raw_decode(text[start:])[0] if start >= 0 else {}
    return [memory["text"] for memory in found.get("memories", [])]


def _words(text: str) -> set[str]:
    return set(re.findall(r"[a-z]{6,}", text.lower()))
