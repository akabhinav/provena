"""Visitors of a website talk with an agent. They have no account, so they see and may do very little."""

from uuid import uuid4

from people import RUNTIME, http, wait_for

NOBODY = str(uuid4())


def test_a_visitor_gets_an_answer_and_nobody_else_can_read_it(asha, dev, agents):
    channel = _open_chat(dev, agents["policy-assistant"])
    address = f"{RUNTIME}{channel['path']}/chat"
    try:
        assert channel["secret"] is None
        assert http.get(address).json() == {"title": "Ask us", "sites": ["https://www.example.com"]}

        sent = _say(address, "How many days of leave do I have?")
        run_id = sent["runId"]
        answer = wait_for(lambda: _answered(address, run_id))
        assert set(answer) == {"runId", "state", "text"}
        assert "leave" in answer["text"].lower()
        assert "[source" not in answer["text"]

        assert _look(address, run_id, key="b" * 64).status_code == 404
        assert http.get(f"{RUNTIME}/v1/runs/{run_id}").status_code == 401
        run = dev.get(f"{RUNTIME}/v1/runs/{run_id}")["run"]
        assert run["origin"] == "WEBSITE"
    finally:
        dev.ask("DELETE", f"{RUNTIME}/v1/channels/{channel['channelId']}")
    assert http.get(address).status_code == 404


def test_the_daily_end_and_the_websites_are_checked(dev, agents):
    channel = _open_chat(dev, agents["policy-assistant"], mostPerDay=1)
    address = f"{RUNTIME}{channel['path']}/chat"
    try:
        # The first test has already used up the one message, or this one does.
        message = {"messageId": NOBODY, "talkId": NOBODY, "text": "Hello"}
        http.post(address, json=message, headers={"X-Visitor-Key": "c" * 64})
        message["messageId"] = str(uuid4())
        refused = http.post(address, json=message, headers={"X-Visitor-Key": "c" * 64})
        assert refused.status_code in (429, 503)
        assert "too many visitors" in refused.json()["message"]
        assert http.post(address, json=message, headers={"X-Visitor-Key": "x"}).status_code == 400
    finally:
        dev.ask("DELETE", f"{RUNTIME}/v1/channels/{channel['channelId']}")
    bad = {"agentId": agents["policy-assistant"], "kind": "WEBSITE", "name": "x", "allowedSenders": ["*; script-src *"]}
    assert dev.ask("POST", f"{RUNTIME}/v1/channels", bad).status_code == 400


def _open_chat(dev, agent_id: str, **more) -> dict:
    wanted = {"agentId": agent_id, "kind": "WEBSITE", "name": "Ask us", "allowedSenders": ["www.example.com"]}
    return dev.post(f"{RUNTIME}/v1/channels", wanted | more)


def _say(address: str, text: str) -> dict:
    message = {"messageId": str(uuid4()), "talkId": str(uuid4()), "text": text}
    return http.post(address, json=message, headers={"X-Visitor-Key": "a" * 64}).raise_for_status().json()


def _look(address: str, run_id: str, key: str = "a" * 64):
    return http.get(f"{address}/{run_id}", headers={"X-Visitor-Key": key})


def _answered(address: str, run_id: str) -> dict | None:
    answer = _look(address, run_id).raise_for_status().json()
    return answer if answer["state"] == "ANSWERED" else None
