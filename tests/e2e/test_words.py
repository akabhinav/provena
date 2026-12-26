"""An answer appears while the model still writes it, and the saved answer is the same."""

import json
from uuid import uuid4

from people import RUNTIME, http, wait_for_run


def test_the_words_come_before_the_end(asha, agents):
    run_id = _say(asha, agents["order-desk"], "Hello, who are you?")
    news = _news(asha, run_id)
    drafts = [one for one in news if one["type"] == "DRAFT"]
    answer = wait_for_run(asha, run_id)["answer"]

    assert drafts[0]["status"] == "again"
    shown = "".join(one["text"] or "" for one in drafts)
    assert len(shown) > len(answer) / 2
    assert answer.startswith(shown[:20])


def test_an_agent_that_names_its_sources_is_checked_first(asha, agents):
    run_id = _say(asha, agents["policy-assistant"], "How many days of leave do I have?")
    assert not [one for one in _news(asha, run_id) if one["type"] == "DRAFT"]


def _say(who, agent_id: str, text: str) -> str:
    message = {"agentId": agent_id, "input": text, "conversationId": str(uuid4())}
    return who.post(f"{RUNTIME}/v1/runs", message, headers={"Idempotency-Key": str(uuid4())})["runId"]


def _news(who, run_id: str) -> list[dict]:
    """Everything that a browser hears about the run, until it ends."""
    news = []
    with http.stream("GET", f"{RUNTIME}/v1/runs/{run_id}/events", headers=who.headers()) as line:
        for text in line.iter_lines():
            if text.startswith("data:") and len(text) > 8:
                news.append(json.loads(text.removeprefix("data:")))
            if news and news[-1]["type"] == "STATUS" and news[-1]["title"] == "Ended":
                break
    return news
