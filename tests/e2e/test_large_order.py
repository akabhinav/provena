"""One large customer order that sixteen agents and their lead carry through the company, talking to each other."""

import json
import random

import pytest
from people import BUSINESS_SIMULATOR, RUNTIME, decide, http, run_agent, wait_for

ENDED = ("FINISHED", "FAILED", "STOPPED")
WRITES = {"orders.confirm", "materials.order", "production.schedule", "shipments.book", "advance_invoices.create"}


def messages_of(who, run_id: str) -> list[dict]:
    return who.get(f"{RUNTIME}/v1/runs/{run_id}/messages")


def done_for(request_id: str) -> dict[str, dict]:
    """What really happened in the practice app for one request."""
    actions = http.get(f"{BUSINESS_SIMULATOR}/done").json()
    return {action["tool"]: action for action in actions if request_id in json.dumps(action)}


def carry_through(who, run_id: str, verdict: str = "approved") -> dict:
    """Answers the cards of all agents of the case until it has ended."""

    def look() -> dict | None:
        runs = {run_id} | {message["toRunId"] for message in messages_of(who, run_id)}
        for card in who.get(f"{RUNTIME}/v1/approvals"):
            if card["runId"] in runs:
                assert decide(who, card, verdict).is_success
        run = who.get(f"{RUNTIME}/v1/runs/{run_id}")
        return run if run["run"]["status"] in ENDED else None

    return wait_for(look, 120)


@pytest.fixture(scope="module")
def order(asha, meera, agents) -> tuple[str, dict, list[dict]]:
    """A good order that a manager approved at every point."""
    request_id = f"BIG-{random.randint(1000, 1999)}"
    run_id = run_agent(asha, agents["large-order"], json.dumps({"request_id": request_id}))
    return request_id, carry_through(meera, run_id), messages_of(meera, run_id)


def said(messages: list[dict], sender: str, receiver: str) -> list[dict]:
    return [message for message in messages if (message["from"], message["to"]) == (sender, receiver)]


def test_the_order_is_really_confirmed_bought_planned_and_billed(order):
    request_id, run, _ = order
    assert run["run"]["status"] == "FINISHED", run
    done = done_for(request_id)
    assert done.keys() == WRITES | {"messages.send"}
    # Each number was worked out by one agent from what others told it.
    assert (done["orders.confirm"]["quantity"], done["orders.confirm"]["unit_price"]) == (5000, 356)
    assert (done["materials.order"]["supplier"], done["materials.order"]["amount"]) == ("Kaveri Paper", 684000)
    assert (done["production.schedule"]["quantity"], done["production.schedule"]["start_in_days"]) == (3800, 6)
    assert done["shipments.book"]["leaves_in_days"] == 16
    assert (done["advance_invoices.create"]["amount"], done["advance_invoices.create"]["tax"]) == (534000, 96120)
    assert "21 days" in done["messages.send"]["text"]


def test_all_sixteen_members_take_part_and_all_questions_are_answered(order):
    _, _, messages = order
    assert len({name for message in messages for name in (message["from"], message["to"])}) == 17
    assert all(message["status"] == "ANSWERED" for message in messages if message["kind"] != "NOTE")
    assert all(message["status"] == "READ" for message in messages if message["kind"] == "NOTE")


def test_two_agents_negotiate_and_remember_what_they_said(order):
    _, _, messages = order
    first, second = said(messages, "price-negotiator", "margin-guard")
    assert first["answer"].startswith("No")
    assert "11 percent" in first["answer"]
    assert second["answer"].startswith("Yes")
    # The guard asked for the cost only once, because it remembered the answer.
    assert len(said(messages, "margin-guard", "cost-accountant")) == 1


def test_a_note_of_one_agent_changes_what_another_one_does(order):
    _, run, messages = order
    assert said(messages, "credit-checker", "price-negotiator")[0]["kind"] == "NOTE"
    assert "30 percent in advance" in run["answer"]
    assert "Vayu Energy Private Limited" in run["answer"]


def test_nothing_happens_when_the_manager_says_no(asha, meera, agents):
    request_id = f"BIG-{random.randint(1000, 1999)}"
    run_id = run_agent(asha, agents["large-order"], json.dumps({"request_id": request_id}))
    run = carry_through(meera, run_id, "rejected")
    assert "is not confirmed, so nothing was ordered" in run["answer"], run
    assert done_for(request_id) == {}


@pytest.mark.parametrize(("request_id", "reason"), [("BIG-2", "It would arrive in 21 days"), ("BIG-3", "may not sell")])
def test_an_order_that_cannot_be_is_declined(asha, meera, agents, request_id, reason):
    run = carry_through(meera, run_agent(asha, agents["large-order"], json.dumps({"request_id": request_id})))
    assert "We do not take" in run["answer"], run
    assert reason in run["answer"]
    done = done_for(request_id)
    assert done.keys() == {"messages.send"}
    assert "blocked" not in done["messages.send"]["text"]


def test_another_company_never_sees_the_messages(lena, order):
    _, run, _ = order
    assert lena.ask("GET", f"{RUNTIME}/v1/runs/{run['run']['runId']}/messages").status_code == 404
