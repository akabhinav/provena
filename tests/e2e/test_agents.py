"""What agents can do, seen from the outside."""

import httpx
from people import MODEL_SIMULATOR, RUNTIME, http, person, run_agent, wait_for, wait_for_run


def test_an_assistant_answers_with_its_source(asha, agents):
    question = "How many days of paid leave does an employee get each year?"
    run = wait_for_run(asha, run_agent(asha, agents["policy-assistant"], question))
    assert "24 days" in run["answer"]
    assert "[source:" in run["answer"]


def test_an_assistant_says_when_it_does_not_know(asha, agents):
    run = wait_for_run(asha, run_agent(asha, agents["policy-assistant"], "Who won the chess final?"))
    assert "could not find" in run["answer"]


def test_a_team_lead_hands_work_to_a_member(asha, agents):
    run = wait_for_run(asha, run_agent(asha, agents["finance-desk"], "Please check invoice INV-1001"))
    assert "matches its purchase order" in run["answer"], run
    assert [member["agentName"] for member in run["teamRuns"]] == ["Invoice checker"]
    member = asha.get(f"{RUNTIME}/v1/runs/{run['teamRuns'][0]['runId']}")
    assert not any("payment" in step["title"].lower() for step in member["steps"])


def test_a_fixed_workflow_follows_its_steps(asha, agents):
    text = '{"invoice_id": "INV-1002"}'
    run = wait_for_run(asha, run_agent(asha, agents["invoice-workflow"], text))
    assert run["answer"] == "Invoice INV-1002 asks for 24000, but its order allows 18000.", run


def test_when_the_model_fails_the_run_still_finishes(asha, agents):
    http.post(f"{MODEL_SIMULATOR}/control", json={"fail": 3}).raise_for_status()
    question = "How many days of paid leave does an employee get each year?"
    run = wait_for_run(asha, run_agent(asha, agents["policy-assistant"], question), seconds=90)
    assert run["run"]["status"] == "FINISHED", run


def test_people_can_watch_a_run_while_it_works(asha, agents):
    http.post(f"{MODEL_SIMULATOR}/control", json={"slow": 1}).raise_for_status()
    run_id = run_agent(asha, agents["policy-assistant"], "How many days of paid leave each year?")
    seen = []
    address = f"{RUNTIME}/v1/runs/{run_id}/events"
    with httpx.stream("GET", address, headers=asha.headers(), timeout=30, trust_env=False) as stream:
        for line in stream.iter_lines():
            if line.startswith("data:"):
                seen.append(line)
            if '"FINISHED"' in line:
                break
    assert any("STEP" in line for line in seen), seen
    assert '"FINISHED"' in seen[-1]


def test_every_step_can_be_replayed(asha, agents):
    run = wait_for_run(asha, run_agent(asha, agents["policy-assistant"], "How many days of paid leave each year?"))
    assert [step["kind"] for step in run["steps"]] == ["MODEL", "SEARCH", "MODEL"]
    content = asha.get(f"{RUNTIME}/v1/runs/{run['run']['runId']}/steps/{run['steps'][0]['key']}")
    assert "Search the documents first" in content["input"]
    assert "knowledge.search" in content["output"]


def test_a_person_can_stop_a_run(agents):
    asha = person("asha")
    http.post(f"{MODEL_SIMULATOR}/control", json={"slow": 3}).raise_for_status()
    run_id = run_agent(asha, agents["policy-assistant"], "How many days of paid leave each year?")
    wait_for(lambda: asha.get(f"{RUNTIME}/v1/runs/{run_id}")["run"]["status"] == "RUNNING")
    asha.post(f"{RUNTIME}/v1/runs/{run_id}/stop")
    assert wait_for_run(asha, run_id)["run"]["status"] == "STOPPED"
