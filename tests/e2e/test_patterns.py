"""Steps that repeat, votes, and agents of other platforms, from start to end."""

import json
from uuid import uuid4

from people import RUNTIME, STUDIO, TOOLS, agent_message, call_as_agent, card_of, decide, http, run_agent, wait_for_run
from setup_company import publish

OFFER = {"supplier": "Kaveri Furniture", "price": 84000, "usual_price": 90000, "days": 10, "needed_in_days": 14, "customers": 3}


def answer_of(who, agent_id: str, task: dict) -> dict:
    run = wait_for_run(who, run_agent(who, agent_id, json.dumps(task)))
    assert run["run"]["status"] == "FINISHED", run
    return run



def test_steps_repeat_until_the_result_is_good(asha, agents):
    run = answer_of(asha, agents["product-text"], {"product": "a box", "facts": "made of oak"})
    assert run["answer"] == "Look at a box, made of oak."
    models = [step for step in run["steps"] if step["kind"] == "MODEL"]
    assert len(models) == 4, "two rounds with a writer and a checker"


def test_a_repeat_gives_up_after_the_last_round(asha, agents):
    run = answer_of(asha, agents["product-text"], {"product": "a tea", "facts": "heals all"})
    assert "No text was good after 3 rounds" in run["answer"]
    assert len([step for step in run["steps"] if step["kind"] == "MODEL"]) == 6


def test_agents_vote_and_the_majority_wins(asha, agents):
    good = answer_of(asha, agents["supplier-vote"], OFFER | {"customers": 0})
    assert "2 of 3 agents said yes" in good["answer"]
    bad = answer_of(asha, agents["supplier-vote"], OFFER | {"customers": 0, "price": 99000})
    assert bad["answer"].startswith("Do not buy")


def test_an_agent_of_another_platform_works_for_us(asha, meera, agents):
    run_id = run_agent(asha, agents["carrier-pickup"], json.dumps({"boxes": 40, "city": "Pune", "date": "2027-01-12"}))
    assert decide(meera, card_of(meera, run_id), "approved").is_success
    run = wait_for_run(asha, run_id)
    assert "Price: 4200 INR" in run["answer"], run


def test_an_agent_of_another_platform_may_say_no(asha, meera, agents):
    run_id = run_agent(asha, agents["carrier-pickup"], json.dumps({"boxes": 900, "city": "Pune", "date": "2027-01-12"}))
    assert decide(meera, card_of(meera, run_id), "approved").is_success
    run = wait_for_run(asha, run_id)
    assert "no truck for more than 500" in run["answer"], run


def test_other_platforms_use_our_agent(dev, agents):
    new = {"agentId": agents["product-text"], "kind": "A2A", "name": f"Partner {uuid4()}"}
    channel = dev.post(f"{RUNTIME}/v1/channels", new)
    try:
        card = http.get(f"{RUNTIME}{channel['path']}/.well-known/agent-card.json").json()
        assert card["supportedInterfaces"][0]["protocolVersion"] == "1.0"
        assert "made up" not in json.dumps(card), "the task of the agent stays a secret"
        task = agent_message(json.dumps({"product": "a box", "facts": "made of oak"}), str(uuid4()))
        assert call_as_agent(channel, "SendMessage", task, "not the secret").status_code in (401, 403)
        first = call_as_agent(channel, "SendMessage", task).json()["result"]["task"]
        assert first["status"]["state"] == "TASK_STATE_COMPLETED", first
        assert first["artifacts"][0]["parts"][0]["text"] == "Look at a box, made of oak."
        assert call_as_agent(channel, "SendMessage", task).json()["result"]["task"]["id"] == first["id"]
        assert call_as_agent(channel, "GetTask", {"id": first["id"]}).json()["result"]["id"] == first["id"]
        assert call_as_agent(channel, "GetTask", {"id": str(uuid4())}).json()["error"]["code"] == -32001
    finally:
        dev.ask("DELETE", f"{RUNTIME}/v1/channels/{channel['channelId']}")


def test_two_companies_with_provena_work_together(dev, lena, agents):
    """Our server and our client speak with each other, across the wall between two companies."""
    new = {"agentId": agents["product-text"], "kind": "A2A", "name": f"Nordlicht {uuid4()}"}
    channel = dev.post(f"{RUNTIME}/v1/channels", new)
    name = f"writer{uuid4().hex[:6]}"
    connection = lena.post(
        f"{TOOLS}/v1/connections",
        {"name": name, "kind": "A2A", "address": f"{RUNTIME}{channel['path']}", "login": {"method": "BEARER"}, "secret": channel["secret"]},
    )
    try:
        tools = lena.post(f"{TOOLS}/v1/connections/{connection['connectionId']}/import", {})
        assert {tool["name"] for tool in tools} == {f"{name}.ask", f"{name}.check"}
        agent_id = lena.post(f"{STUDIO}/v1/agents", {"name": f"Buyer {name}", "type": "workflow"})["agentId"]
        spec = lena.get(f"{STUDIO}/v1/agents/{agent_id}")
        draft = spec["draft"] | {
            "rollout": {"start_in": "live"},
            "tools": [{"name": f"{name}.ask", "autonomy": "act", "approver": "role:manager"}],
            "steps": [
                {
                    "id": "ask",
                    "kind": "tool",
                    "tool": f"{name}.ask",
                    "arguments": {"message": '{"product": "a box", "facts": "made of oak"}'},
                    "next": "done",
                },
                {"id": "done", "kind": "end", "answer": "It said: {{steps.ask.text}}"},
            ],
        }
        lena.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": spec["revision"], "spec": draft})
        case = {
            "name": "It passes on the answer",
            "input": "{}",
            "toolAnswers": {f"{name}.ask": {"state": "completed", "text": "Hello", "task_id": "t"}},
            "isApproved": True,
            "isCritical": False,
            "expects": {"answerHas": ["Hello"]},
        }
        lena.put(f"{STUDIO}/v1/agents/{agent_id}/test-cases", {"content": case, "isConfirmed": True})
        publish(lena, agent_id)
        assert wait_for_run(lena, run_agent(lena, agent_id, "{}"))["answer"] == "It said: Look at a box, made of oak."
    finally:
        dev.ask("DELETE", f"{RUNTIME}/v1/channels/{channel['channelId']}")
        lena.ask("DELETE", f"{TOOLS}/v1/connections/{connection['connectionId']}")
