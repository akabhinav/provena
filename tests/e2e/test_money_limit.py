"""A company says how much money its models may cost in a month."""

from uuid import uuid4

from people import MODELS, RUNTIME, STUDIO, http, wait_for

MONEY = f"{MODELS}/v1/usage/money"
QUESTION = {"wish": "Water the plants, see the helpful documents"}


def test_admins_are_warned_and_at_the_limit_nothing_more_is_spent(lena):
    address = f"money.{uuid4().hex[:6]}@example.com"
    lena.post(f"{RUNTIME}/v1/notice-targets", {"role": "admin", "kind": "EMAIL", "address": address})
    try:
        lena.post(f"{STUDIO}/v1/agent-plans", QUESTION)
        spent = lena.get(MONEY)["spent"]
        assert spent > 0

        # The limit has two decimals, and a tiny one is reached at once.
        state = lena.put(MONEY, {"perMonth": 0.01, "currency": "INR", "warnAt": 80})
        while state["level"] != "REACHED":
            lena.post(f"{STUDIO}/v1/agent-plans", QUESTION)
            state = lena.put(MONEY, {"perMonth": 0.01, "currency": "INR", "warnAt": 80})
        refused = lena.ask("POST", f"{STUDIO}/v1/agent-plans", QUESTION)
        assert (refused.status_code, refused.json()["code"]) == (402, "budget_used_up")
        assert "spending limit" in refused.json()["message"]
        assert wait_for(lambda: _mails(address)) == ["Your agents have stopped: the spending limit is reached"]

        assert lena.put(MONEY, {"perMonth": 100000, "currency": "INR", "warnAt": 80})["level"] == "FINE"
        lena.post(f"{STUDIO}/v1/agent-plans", QUESTION)
    finally:
        lena.ask("DELETE", MONEY)
        for target in lena.get(f"{RUNTIME}/v1/notice-targets"):
            lena.ask("DELETE", f"{RUNTIME}/v1/notice-targets/{target['targetId']}")


def test_only_an_admin_changes_the_limit(asha, lena):
    limit = {"perMonth": 5, "currency": "INR", "warnAt": 80}
    assert asha.ask("PUT", MONEY, limit).status_code == 403
    assert lena.ask("PUT", MONEY, limit | {"currency": "XYZ"}).status_code == 400
    assert lena.ask("PUT", MONEY, limit | {"warnAt": 100}).status_code == 400
    assert lena.ask("PUT", MONEY, limit | {"perMonth": 0}).status_code == 400


def _mails(address: str) -> list[str]:
    found = http.get("http://localhost:8025/api/v1/search", params={"query": f"to:{address}"}).json()
    return [mail["Subject"] for mail in found["messages"]]
