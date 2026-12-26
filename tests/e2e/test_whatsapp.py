"""People write to an agent with WhatsApp. A practice app plays Meta."""

import hashlib
import hmac
import json
from collections.abc import Iterator
from uuid import uuid4

import pytest
from people import BUSINESS_SIMULATOR, RUNTIME, http, wait_for

APP_SECRET = "0123456789abcdef0123456789abcdef"


@pytest.fixture
def channel(dev, agents) -> Iterator[dict]:
    account = str(uuid4().int)[:15]
    wanted = {
        "agentId": agents["policy-assistant"],
        "kind": "WHATSAPP",
        "name": "Ask HR",
        "signingSecret": APP_SECRET,
        "botToken": f"token-of-{account}",
        "account": account,
        "mostPerDay": 100000,
    }
    made = dev.post(f"{RUNTIME}/v1/channels", wanted)
    yield made | {"account": account, "address": f"{RUNTIME}{made['path']}"}
    dev.ask("DELETE", f"{RUNTIME}/v1/channels/{made['channelId']}")


def message(text: str | None, **more) -> dict:
    content = {"type": "text", "text": {"body": text}} if text else {"type": "image", "image": {"id": "1"}}
    return {"from": "919876543210", "id": f"wamid.{uuid4()}"} | content | more


def deliver(channel: dict, *messages: dict, secret: str = APP_SECRET, account: str | None = None):
    value = {"metadata": {"phone_number_id": account or channel["account"]}, "messages": messages}
    body = json.dumps({"object": "whatsapp_business_account", "entry": [{"changes": [{"value": value}]}]})
    signature = hmac.new(secret.encode(), body.encode(), hashlib.sha256).hexdigest()
    headers = {"X-Hub-Signature-256": f"sha256={signature}", "Content-Type": "application/json"}
    return http.post(channel["address"], content=body, headers=headers)


def answers(channel: dict, count: int = 1) -> list[dict]:
    def look() -> list[dict] | None:
        sent = http.get(f"{BUSINESS_SIMULATOR}/whatsapp/{channel['account']}/sent").json()
        texts = [one for one in sent if one.get("type") == "text"]
        return texts if len(texts) >= count else None

    return wait_for(look)


def runs_of(dev, channel: dict) -> list[dict]:
    runs = dev.get(f"{RUNTIME}/v1/runs?agentId={channel['agentId']}&limit=50")
    return [run for run in runs if run["origin"] == "WHATSAPP"]


def test_a_person_gets_an_answer_in_whatsapp(dev, channel):
    question = message("How many days of leave do I have?")
    assert deliver(channel, question).status_code == 200
    assert deliver(channel, question).status_code == 200, "Meta sends a message again when it is not sure"

    [answer] = answers(channel)
    assert answer["to"] == "919876543210"
    assert "leave" in answer["text"]["body"].lower() and "[source" not in answer["text"]["body"]

    deliver(channel, message("And how many can I carry over?"))
    assert len(answers(channel, 2)) == 2
    talks = {dev.get(f"{RUNTIME}/v1/runs/{one['runId']}")["run"]["conversationId"] for one in runs_of(dev, channel)[:2]}
    assert len(talks) == 1, "the second message goes on with the same talk"


def test_a_person_without_a_visible_number_and_a_picture(channel):
    hidden = message("How many days of leave do I have?", from_user_id="IN.42")
    del hidden["from"]
    deliver(channel, hidden)
    [answer] = answers(channel)
    assert answer["recipient"] == "IN.42" and "to" not in answer
    deliver(channel, message(None))
    assert "only read text" in answers(channel, 2)[1]["text"]["body"]


def test_only_meta_can_deliver_messages(channel):
    assert deliver(channel, message("Hello"), secret="f" * 32).status_code == 403
    assert http.post(channel["address"], json={"entry": []}).status_code == 403
    assert deliver(channel, message("Hello"), account="999999").status_code == 200
    assert http.get(f"{BUSINESS_SIMULATOR}/whatsapp/{channel['account']}/sent").json() == []


def test_meta_can_check_the_address(channel):
    ask = {"hub.mode": "subscribe", "hub.verify_token": channel["secret"], "hub.challenge": "1158201444"}
    answer = http.get(channel["address"], params=ask)
    assert answer.status_code == 200 and answer.text == "1158201444"
    assert answer.headers["content-type"].startswith("text/plain")
    assert http.get(channel["address"], params=ask | {"hub.verify_token": "wrong"}).status_code == 403


def test_a_channel_can_be_only_for_some_numbers(dev, agents):
    wanted = {"agentId": agents["policy-assistant"], "kind": "WHATSAPP", "name": "x", "allowedSenders": ["me"]}
    keys = {"signingSecret": APP_SECRET, "botToken": "t", "account": "123456"}
    assert dev.ask("POST", f"{RUNTIME}/v1/channels", wanted).status_code == 400
    assert "phone number" in dev.ask("POST", f"{RUNTIME}/v1/channels", wanted | keys).json()["message"]
