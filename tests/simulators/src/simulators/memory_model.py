"""How the simulated model plays the examples for memory. Fixed rules, no intelligence."""

import json
import re
from typing import NamedTuple

Move = tuple[str, dict] | str
KNOWN = re.compile(r"^- \((facts|lessons|people|cases)\) (.*)", re.MULTILINE)


class Heard(NamedTuple):
    """What an agent has in front of it: the task, all that it was told, and what its tools said."""

    task: str
    all: str
    results: dict[str, str]

    def known(self, *kinds: str) -> list[str]:
        return [text for kind, text in KNOWN.findall(self.all) if kind in kinds]


def play_memory(name: str, heard: Heard) -> Move | None:
    """The next move of one of these agents, or nothing if it is another agent."""
    script = next((script for start, script in AGENTS.items() if name.startswith(start)), None)
    return script(heard) if script else None


def _keep(heard: Heard, kind: str, text: str, answer: str) -> Move:
    if "memory__save" not in heard.results:
        return "memory__save", {"kind": kind, "text": text}
    is_saved = "Saved" in heard.results["memory__save"]
    return answer if is_saved else f"I cannot keep that. {heard.results['memory__save']}"


def _look_up(heard: Heard, *kinds: str) -> Move:
    """First what the agent knows from the start, and then what a search finds."""
    fitting = about(heard.task, heard.known(*kinds))
    if not fitting and "memory__search" not in heard.results:
        return "memory__search", {"query": heard.task}
    fitting = fitting or about(heard.task, _found(heard.results["memory__search"]))
    return "I remember this: " + " ".join(fitting) if fitting else "I do not know that yet."


def _helper(heard: Heard) -> Move:
    if heard.task.startswith("I like"):
        return _keep(heard, "people", heard.task, "I will remember that.")
    if heard.task.startswith("Remember"):
        text = re.sub(r"^Remember (that )?", "", heard.task)
        return _keep(heard, "facts", text, "I will remember that.")
    return _look_up(heard, "facts", "people")


def _reply_writer(heard: Heard) -> Move:
    if heard.task.startswith("Next time"):
        return _keep(heard, "lessons", heard.task, "I will do that next time.")
    is_sorry = any("sorry" in lesson for lesson in heard.known("lessons"))
    return (
        "We are sorry. " if is_sorry else ""
    ) + "We are looking for your parcel and will write to you today."


def _briefing(heard: Heard) -> Move:
    if heard.task.startswith("I like"):
        return _keep(heard, "people", heard.task, "I will remember that.")
    wishes = heard.known("people")
    return "Here is your briefing: two meetings and one deadline." + (
        f" You told me: {wishes[0]}" if wishes else ""
    )


def _repair_desk(heard: Heard) -> Move:
    if "?" in heard.task:
        return _look_up(heard, "cases")
    return "I noted this. There is nothing else to do."


def _delay_watcher(heard: Heard) -> Move:
    if "shipments__late" not in heard.results:
        return "shipments__late", {}
    late = _json_in(heard.results["shipments__late"]).get("shipments", [])
    if not late:
        return "Nothing new."
    text = " ".join(
        f"Shipment {one['shipment_id']} for {one['customer']} is {one['days_late']} days late."
        for one in late
    )
    return _keep(heard, "facts", text, text)


AGENTS = {
    "Account helper": _helper,
    "Memory: facts": _helper,
    "Memory: lessons": _reply_writer,
    "Memory: people": _briefing,
    "Memory: past cases": _repair_desk,
    "Shared memory: delay watcher": _delay_watcher,
    "Shared memory: delivery helper": lambda heard: _look_up(heard, "facts"),
}


def about(task: str, memories: list[str]) -> list[str]:
    return [text for text in memories if _words(text) & _words(task)]


def _found(text: str) -> list[str]:
    return [memory["text"] for memory in _json_in(text).get("memories", [])]


def _json_in(text: str) -> dict:
    start = text.find("{")
    return json.JSONDecoder().raw_decode(text[start:])[0] if start >= 0 else {}


def _words(text: str) -> set[str]:
    return set(re.findall(r"[a-z]{6,}", text.lower()))
