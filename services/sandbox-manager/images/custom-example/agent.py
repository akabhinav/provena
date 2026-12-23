"""An example of an agent of your own: it spends a budget on the items that run out first.

The choice is plain code, so it is always the best one. Only the last sentence comes from a model. The agent holds
no key: its token works for this one run, and both gateways check what it may do.
"""

import json
import os
import sys
import urllib.error
import urllib.request
from itertools import combinations

TOKEN = os.environ["PROVENA_TOKEN"]
MODELS = os.environ["PROVENA_MODEL_URL"]
TOOLS = os.environ["PROVENA_TOOLS_URL"]
MOST_ITEMS = 15


def send(address: str, body: dict) -> dict:
    headers = {"Authorization": f"Bearer {TOKEN}", "Content-Type": "application/json"}
    request = urllib.request.Request(address, json.dumps(body).encode(), headers)
    with urllib.request.urlopen(request, timeout=30) as answer:
        return json.load(answer)


def use_tool(name: str, arguments: dict) -> dict:
    """The key stays the same in a second try, so nothing can happen twice."""
    outcome = send(f"{TOOLS}/tools/{name}/invoke", {"key": name, "arguments": arguments})
    if outcome["status"] != "finished":
        sys.exit(f"{name} did not work: {outcome['reason']}")
    return outcome["result"]


def ask_model(question: str) -> str:
    body = {"model": "fast", "messages": [{"role": "user", "content": question}]}
    return send(f"{MODELS}/v1/chat/completions", body)["choices"][0]["message"]["content"]


def best_plan(items: list[dict], budget: float) -> list[dict]:
    """Tries every set of items. An item that runs out sooner is worth more."""
    items = items[:MOST_ITEMS]
    plans = [plan for size in range(len(items) + 1) for plan in combinations(items, size)]
    affordable = [plan for plan in plans if sum(item["price"] for item in plan) <= budget]
    return list(max(affordable, key=lambda plan: sum(1 / max(item["days_left"], 1) for item in plan)))


def read_task(text: str) -> dict | None:
    """Anybody can send any text, so a wrong one gets an answer and not a crash."""
    try:
        task = json.loads(text)
    except ValueError:
        return None
    return task if isinstance(task, dict) and isinstance(task.get("budget"), int | float) else None


def main() -> None:
    task = read_task(json.load(sys.stdin)["input"])
    if task is None:
        print('I plan orders. Start me with a budget, such as {"budget": 4000}.')
        return
    # A test case brings its items along, because an agent of your own gets no answers from apps in a test.
    items = task.get("items") or use_tool("stock.low", {})["items"]
    plan = best_plan(items, task["budget"])
    if not plan:
        print("The budget is too small for any item.")
        return
    names = ", ".join(item["name"] for item in plan)
    cost = sum(item["price"] for item in plan)
    note = ask_model(f"Write one sentence for a buyer. We order these items first, because they run out soon: {names}")
    print(f"Order {names} for {cost} INR.\n{note}")


if __name__ == "__main__":
    try:
        main()
    except urllib.error.HTTPError as refused:
        sys.exit(f"The gateway answered {refused.code}: {refused.read().decode()[:300]}")
