"""The judge looks at real runs, people say what they think, and an agent that gets worse is noticed."""

from concurrent.futures import ThreadPoolExecutor
from uuid import uuid4

import setup_company
from people import RUNTIME, http, wait_for
from test_quality import measure

MAILBOX = "http://localhost:8025/api/v1/search"


def ask(who, agent_id: str, text: str) -> str:
    headers = {"Idempotency-Key": uuid4().hex}
    answer = who.ask("POST", f"{RUNTIME}/v1/runs", {"agentId": agent_id, "input": text}, headers=headers)
    return answer.raise_for_status().json()["runId"]


def live_agent(who, name: str, rule: str | None = None) -> str:
    agent_id = setup_company.create_agent(who, "policy-assistant", f"{name} {uuid4().hex[:6]}")
    if rule:
        measure(who, agent_id, {"name": "Our tone", "rule": rule})
    setup_company.publish(who, agent_id)
    return agent_id


def scores_of(who, run_id: str) -> list[dict]:
    return wait_for(lambda: who.get(f"{RUNTIME}/v1/runs/{run_id}/scores"), 60)


def test_people_are_told_once_when_an_agent_gets_worse_and_the_alert_ends(dev, asha):
    address = f"quality-{uuid4().hex[:8]}@lotus.example"
    dev.post(f"{RUNTIME}/v1/notice-targets", {"role": "builder", "kind": "EMAIL", "address": address})
    target = next(one for one in dev.get(f"{RUNTIME}/v1/notice-targets") if one["address"] == address)
    agent_id = live_agent(asha, "Worse", "The answer greets people by name. Otherwise score low.")
    asha.put(f"{RUNTIME}/v1/agents/{agent_id}/live-check", {"share": 100, "alertBelow": 0.7})

    with ThreadPoolExecutor(4) as together:
        runs = list(together.map(lambda _: ask(asha, agent_id, "How many days of leave do I get?"), range(7)))
    for run_id in runs:
        assert scores_of(asha, run_id)[0]["metric"] == "Our tone"

    def alerts() -> list[dict]:
        return [one for one in asha.get(f"{RUNTIME}/v1/quality-alerts") if one["agentId"] == agent_id]

    (alert,) = wait_for(alerts)
    assert (alert["metric"], round(alert["average"], 2)) == ("Our tone", 0.3)
    mails = wait_for(lambda: http.get(MAILBOX, params={"query": f"to:{address}"}).json()["messages"])
    assert len(mails) == 1, "one message, not one for each bad run"
    assert "got worse" in mails[0]["Subject"]

    live = asha.get(f"{RUNTIME}/v1/agents/{agent_id}/live-quality")
    assert live["metrics"][0]["runs"] == 7
    asha.put(f"{RUNTIME}/v1/agents/{agent_id}/live-check", {"share": 0, "alertBelow": None})
    assert alerts() == []
    dev.ask("DELETE", f"{RUNTIME}/v1/notice-targets/{target['targetId']}").raise_for_status()


def test_no_real_run_is_measured_before_somebody_asks_for_it(asha):
    agent_id = live_agent(asha, "Quiet")
    run_id = ask(asha, agent_id, "How many days of leave do I get?")
    wait_for(lambda: asha.get(f"{RUNTIME}/v1/runs/{run_id}")["run"]["status"] == "FINISHED")
    live = asha.get(f"{RUNTIME}/v1/agents/{agent_id}/live-quality")
    assert live["check"]["share"] == 0 and live["metrics"] == []


def test_people_review_runs_and_see_how_often_the_judge_agrees(asha, meera, lena):
    agent_id = live_agent(asha, "Reviewed")
    asha.put(f"{RUNTIME}/v1/agents/{agent_id}/live-check", {"share": 100, "alertBelow": None})
    liked, disliked = (ask(asha, agent_id, "How many days of leave do I get?") for _ in range(2))
    for run_id in (liked, disliked):
        scores_of(asha, run_id)
    thumb = {"isGood": False, "comment": "It must say how to ask for leave"}
    asha.put(f"{RUNTIME}/v1/runs/{disliked}/thumb", thumb)

    board = meera.get(f"{RUNTIME}/v1/agents/{agent_id}/reviews")
    assert [(item["runId"], item["reason"]) for item in board["waiting"]] == [
        (disliked, "THUMBS_DOWN"),
        (liked, "CHECK_JUDGE"),
    ]
    assert board["waiting"][0]["thumbs"][0]["comment"] == thumb["comment"]

    meera.put(f"{RUNTIME}/v1/runs/{liked}/review", {"isGood": True})
    meera.put(f"{RUNTIME}/v1/runs/{disliked}/review", {"isGood": False, "comment": "Asha is right"})
    board = meera.get(f"{RUNTIME}/v1/agents/{agent_id}/reviews")
    assert board["waiting"] == []
    assert board["agreement"] == {"both": 2, "tooKind": 1, "tooStrict": 0}
    assert asha.get(f"{RUNTIME}/v1/runs/{disliked}/opinions")["review"]["comment"] == "Asha is right"

    assert lena.ask("PUT", f"{RUNTIME}/v1/runs/{liked}/thumb", {"isGood": True}).status_code == 404
    assert lena.get(f"{RUNTIME}/v1/agents/{agent_id}/reviews")["waiting"] == []
