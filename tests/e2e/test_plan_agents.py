"""An agent grows from one wish, reads its skills, and follows the rules of the company."""

from uuid import uuid4

import setup_company
from people import RUNTIME, STUDIO, run_agent, wait_for, wait_for_run


def test_a_wish_becomes_a_tested_agent(asha, dev):
    wish = {"wish": "Check each invoice against its purchase order and schedule the payment"}
    asked = asha.post(f"{STUDIO}/v1/agent-plans", wish)
    assert asked["design"] is None
    question = asked["questions"][0]
    replies = [{"question": question["question"], "answer": question["choices"][0]}]
    design = asha.post(f"{STUDIO}/v1/agent-plans", wish | {"replies": replies})["design"]

    assert design["problems"] == []
    assert design["words"]["does"] and design["words"]["never"]
    payment = next(tool for tool in design["spec"]["tools"] if tool["name"] == "payments.schedule")
    assert payment["autonomy"] == "ask_first"
    name = f"Planned {uuid4().hex[:6]}"
    planned = {"name": name, "spec": design["spec"], "tests": design["tests"][:2]}
    agent = asha.post(f"{STUDIO}/v1/agents/planned", planned)
    assert agent["draft"]["name"] == name
    assert agent["draft"]["rollout"] == {"start_in": "suggest"}
    cases = asha.get(f"{STUDIO}/v1/agents/{agent['agentId']}/test-cases")
    assert [case["isConfirmed"] for case in cases] == [True, True]
    assert setup_company.publish(dev, agent["agentId"])["liveVersion"] == 1


def test_a_plan_names_what_is_missing_and_what_is_wrong(asha):
    plan = asha.post(f"{STUDIO}/v1/agent-plans", {"wish": "Water the plants, see the helpful documents"})
    assert plan["design"]["words"]["missing"] == ["Connect the app that has the records"]
    assert [problem["rule"] for problem in plan["design"]["problems"]] == ["knowledge-missing"]


def test_an_agent_reads_a_skill_only_when_it_needs_it(asha, dev):
    agent_id = setup_company.create_agent(asha, "invoice-checker", f"Skilled {uuid4().hex[:6]}")
    view = asha.get(f"{STUDIO}/v1/agents/{agent_id}")
    skill = {"name": "Late invoices", "when": "an invoice came too late", "text": "Say sorry first."}
    spec = view["draft"] | {"skills": [skill]}
    assert asha.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": 1, "spec": spec})["problems"] == []

    prompt = asha.post(f"{RUNTIME}/v1/prompt", {"spec": spec, "companyRules": "Write in English."})
    assert "- Late invoices: an invoice came too late" in prompt["text"]
    assert "Write in English." in prompt["text"]
    assert "Say sorry first." not in prompt["text"]
    assert "skill.read" in [tool["name"] for tool in prompt["tools"]]

    setup_company.publish(dev, agent_id)
    run = wait_for_run(asha, run_agent(asha, agent_id, "What do we do about late invoices?"))
    assert "Say sorry first." in run["answer"]
    assert "SKILL" in [step["kind"] for step in run["steps"]]


def test_the_rules_of_the_company_reach_an_agent_with_its_next_version(asha, dev):
    address = f"{STUDIO}/v1/company/rules"
    before = dev.get(address)["text"]
    name = f"Ruled {uuid4().hex[:6]}"
    agent_id = setup_company.create_agent(dev, "policy-assistant", name)
    setup_company.publish(dev, agent_id)
    try:
        assert asha.ask("PUT", address, {"text": "x"}).status_code == 403
        assert name in dev.put(address, {"text": f"Rule {uuid4().hex}"})["behind"]
        setup_company.publish(dev, agent_id, "With the new rules")
        assert name not in dev.get(address)["behind"]
        bundle = dev.get(f"{STUDIO}/v1/agents/{agent_id}/versions")[0]["bundle"]
        assert bundle["companyRules"] == dev.get(address)["text"]
    finally:
        dev.put(address, {"text": before})


def test_the_copilot_finds_a_fix_for_what_went_wrong(asha):
    agent_id = setup_company.create_agent(asha, "policy-assistant", f"Fixed {uuid4().hex[:6]}")
    question = {
        "message": "Find the cause and fix it",
        "spec": asha.get(f"{STUDIO}/v1/agents/{agent_id}")["draft"],
        "wentWrong": ["Sick leave: the answer does not name a source"],
    }
    answer = asha.post(f"{STUDIO}/v1/copilot", question)
    assert answer["changes"][0]["path"] == "/role"
    assert "does not name a source" not in answer["changes"][0]["value"]
