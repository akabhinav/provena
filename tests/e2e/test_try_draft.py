"""A builder talks with a draft. A model plays the apps, so nothing real happens."""

from uuid import uuid4

import setup_company
from people import RUNTIME, STUDIO, wait_for_run


def test_a_draft_answers_before_it_is_tested(asha, dev):
    agent_id = setup_company.create_agent(asha, "invoice-checker", f"Tried {uuid4().hex[:6]}")
    talk = {"input": "Check invoice INV-9999", "conversationId": str(uuid4())}
    started = asha.post(f"{STUDIO}/v1/agents/{agent_id}/draft/runs", talk)

    run = wait_for_run(asha, started["runId"])
    assert run["run"]["status"] == "FINISHED"
    assert run["run"]["version"] == -1
    # The real finance app has no such invoice. The played one has.
    assert ("invoices.get", "finished") in [(step["title"], step["status"]) for step in run["steps"]]
    latest = asha.get(f"{RUNTIME}/v1/runs?agentId={agent_id}")
    assert latest == [], "a try is no real work"


def test_a_draft_with_a_mistake_says_what_to_fix(asha):
    agent_id = setup_company.create_agent(asha, "policy-assistant", f"Broken {uuid4().hex[:6]}")
    view = asha.get(f"{STUDIO}/v1/agents/{agent_id}")
    spec = view["draft"] | {"knowledge": ["no-such-collection"]}
    asha.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": view["revision"], "spec": spec})
    talk = {"input": "Hello", "conversationId": str(uuid4())}
    refused = asha.ask("POST", f"{STUDIO}/v1/agents/{agent_id}/draft/runs", talk)
    assert refused.status_code == 409
    assert refused.json()["code"] == "not_ready"
