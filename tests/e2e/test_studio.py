"""Building, testing, publishing and sharing agents."""

from uuid import uuid4

import setup_company
from people import RUNTIME, STUDIO, run_agent, wait_for, wait_for_run


def test_the_copilot_proposes_and_the_person_decides(asha):
    agent_id = setup_company.create_agent(asha, "invoice-checker", f"Draft {uuid4().hex[:6]}")
    agent = asha.get(f"{STUDIO}/v1/agents/{agent_id}")
    question = {"message": "Ask a person for payments above 10,000", "spec": agent["draft"]}
    answer = asha.post(f"{STUDIO}/v1/copilot", question)
    assert answer["changes"] == [{"kind": "set", "path": "/tools/2/acts_alone_up_to/max", "value": 10000}]
    assert answer["problems"] == []
    assert asha.get(f"{STUDIO}/v1/agents/{agent_id}")["revision"] == 1

    save = {"revision": 1, "spec": answer["proposal"]}
    assert asha.put(f"{STUDIO}/v1/agents/{agent_id}/draft", save)["revision"] == 2
    late = asha.ask("PUT", f"{STUDIO}/v1/agents/{agent_id}/draft", save)
    assert late.status_code == 409


def test_a_dangerous_design_is_named_and_cannot_be_tested(asha):
    agent_id = setup_company.create_agent(asha, "invoice-checker", f"Draft {uuid4().hex[:6]}")
    draft = asha.get(f"{STUDIO}/v1/agents/{agent_id}")["draft"]
    del draft["tools"][2]["acts_alone_up_to"]
    saved = asha.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": 1, "spec": draft})
    assert saved["problems"]
    version = {"revision": 2, "note": "Too free"}
    assert asha.ask("POST", f"{STUDIO}/v1/agents/{agent_id}/versions", version).status_code == 409


def test_a_version_that_fails_its_tests_cannot_be_published(asha):
    agent_id = setup_company.create_agent(asha, "invoice-checker", f"Draft {uuid4().hex[:6]}")
    expects = {"answerHas": ["a word that never comes"]}
    content = {"name": "Impossible", "input": "Check invoice INV-1", "isApproved": False, "isCritical": True}
    asha.put(f"{STUDIO}/v1/agents/{agent_id}/test-cases", {"content": content | {"expects": expects}, "isConfirmed": True})
    address = f"{STUDIO}/v1/agents/{agent_id}/versions"
    asha.post(address, {"revision": 1, "note": "Will fail"})
    failed = wait_for(lambda: next((v for v in asha.get(address) if v["status"] == "FAILED"), None), 90)
    assert any("Impossible" in problem for problem in failed["problems"])
    assert asha.ask("POST", f"{address}/1/publish").status_code == 409


def test_a_bad_version_is_rolled_back_in_one_step(dev, asha):
    agent_id = setup_company.create_agent(dev, "policy-assistant", f"Rollback {uuid4().hex[:6]}")
    setup_company.publish(dev, agent_id)
    assert setup_company.publish(dev, agent_id, "Second version")["liveVersion"] == 2
    change = {"liveVersion": 1, "mode": "suggest", "isPaused": False}
    dev.put(f"{STUDIO}/v1/agents/{agent_id}/deployment", change)
    wait_for(lambda: dev.get(f"{STUDIO}/v1/agents/{agent_id}/deployment/sent"))
    run = wait_for_run(asha, run_agent(asha, agent_id, "How many days of paid leave each year?"))
    assert run["run"]["version"] == 1


def test_a_real_run_becomes_a_test_case(asha, agents):
    agent_id = agents["policy-assistant"]
    run_id = run_agent(asha, agent_id, "How many days of paid leave each year?")
    wait_for_run(asha, run_id)
    saved = asha.post(f"{STUDIO}/v1/agents/{agent_id}/test-cases/from-run", {"runId": run_id})
    assert not saved["isConfirmed"]
    assert "knowledge.search" in saved["content"]["toolAnswers"]
    case_id = saved["content"]["caseId"]
    asha.ask("DELETE", f"{STUDIO}/v1/agents/{agent_id}/test-cases/{case_id}")


def test_test_cases_are_drafted_but_wait_for_a_person(asha, agents):
    address = f"{STUDIO}/v1/agents/{agents['invoice-checker']}/test-cases"
    drafted = asha.post(f"{address}/draft")
    assert len(drafted) == 2
    assert not any(case["isConfirmed"] for case in drafted)
    for case in drafted:
        asha.ask("DELETE", f"{address}/{case['content']['caseId']}")


def test_a_shared_agent_is_reviewed_and_starts_careful_in_its_new_company(dev, lena):
    agent_id = setup_company.create_agent(dev, "policy-assistant", f"Shared {uuid4().hex[:6]}")
    setup_company.publish(dev, agent_id)
    new = {"agentId": agent_id, "version": 1, "summary": "Answers questions about policies"}
    package = dev.post(f"{STUDIO}/v1/packages", new)
    address = f"{STUDIO}/v1/packages/{package['packageId']}"
    assert lena.ask("POST", f"{address}/install").status_code == 404
    assert lena.ask("PUT", f"{address}/review", {"status": "LISTED"}).status_code == 403
    dev.put(f"{address}/review", {"status": "LISTED"})

    copy = lena.post(f"{address}/install")
    assert copy["agentId"] != agent_id
    assert copy["draft"]["rollout"]["start_in"] == "suggest"
    assert any("policies" in problem["message"] for problem in copy["problems"])
    dev.put(f"{address}/review", {"status": "BLOCKED"})
    assert lena.ask("POST", f"{address}/install").status_code == 404


def test_admins_can_see_who_did_what(dev, asha):
    address = f"{STUDIO}/v1/audit?from=2020-01-01&to=2100-01-01"
    assert "agent.publish" in {event["action"] for event in dev.get(address)}
    assert asha.ask("GET", address).status_code == 403
    assert dev.get(f"{RUNTIME}/v1/stats?days=1")
