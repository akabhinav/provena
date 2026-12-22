"""The promise about companies: one never sees or touches anything of another."""

import pytest
from people import KNOWLEDGE, MODELS, RUNTIME, SANDBOX, STUDIO, TOOLS, http, run_agent, wait_for_run


def test_another_company_sees_nothing(asha, lena, agents):
    agent_id = agents["policy-assistant"]
    run_id = run_agent(asha, agent_id, "How many days of paid leave each year?")
    wait_for_run(asha, run_id)
    collection = asha.get(f"{KNOWLEDGE}/v1/collections")[0]["collectionId"]
    for address in (
        f"{STUDIO}/v1/agents/{agent_id}",
        f"{STUDIO}/v1/agents/{agent_id}/versions",
        f"{STUDIO}/v1/agents/{agent_id}/test-cases",
        f"{RUNTIME}/v1/runs/{run_id}",
        f"{RUNTIME}/v1/runs/{run_id}/record",
        f"{RUNTIME}/v1/runs/{run_id}/events",
        f"{KNOWLEDGE}/v1/collections/{collection}",
    ):
        assert lena.ask("GET", address).status_code == 404, address
    mine = {run["runId"] for run in asha.get(f"{RUNTIME}/v1/runs?limit=200")}
    theirs = {run["runId"] for run in lena.get(f"{RUNTIME}/v1/runs?limit=200")}
    assert not mine & theirs
    names = {agent["shortName"] for agent in lena.get(f"{STUDIO}/v1/agents")}
    assert "finance-desk" not in names
    assert "invoices.get" not in {tool["name"] for tool in lena.get(f"{TOOLS}/v1/tools")}


def test_another_company_cannot_start_or_stop_anything(asha, lena, agents):
    body = {"agentId": agents["policy-assistant"], "input": "Hello"}
    key = {"Idempotency-Key": "from-outside"}
    assert lena.ask("POST", f"{RUNTIME}/v1/runs", body, headers=key).status_code == 404
    address = f"{STUDIO}/v1/agents/{agents['policy-assistant']}/deployment"
    change = {"liveVersion": 1, "mode": "suggest", "isPaused": True}
    assert lena.ask("PUT", address, change).status_code == 404


@pytest.mark.parametrize(
    "address",
    [
        f"{RUNTIME}/internal/releases",
        f"{TOOLS}/internal/tool-calls",
        f"{MODELS}/internal/completions",
        f"{SANDBOX}/internal/sandboxes",
        f"{KNOWLEDGE}/internal/search",
    ],
)
def test_people_cannot_use_the_doors_between_services(dev, address):
    assert http.post(address, json={}).status_code == 401
    assert dev.ask("POST", address, {}).status_code == 403
