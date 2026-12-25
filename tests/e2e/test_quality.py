"""Scores from the AI judge, and what they mean for a release."""

from uuid import uuid4

import setup_company
from people import RUNTIME, STUDIO, wait_for


def version_after_tests(who, agent_id: str, note: str = "First version") -> dict:
    revision = who.get(f"{STUDIO}/v1/agents/{agent_id}")["revision"]
    address = f"{STUDIO}/v1/agents/{agent_id}/versions"
    number = who.post(address, {"revision": revision, "note": note})["bundle"]["version"]

    def look() -> dict | None:
        version = next(one for one in who.get(address) if one["bundle"]["version"] == number)
        return version if version["status"] != "TESTING" else None

    return wait_for(look, 120)


def measure(who, agent_id: str, *metrics: dict) -> None:
    view = who.get(f"{STUDIO}/v1/agents/{agent_id}")
    spec = view["draft"]
    spec["release"] = spec.get("release", {}) | {"metrics": list(metrics)}
    who.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": view["revision"], "spec": spec})


def test_every_test_run_gets_scores_with_reasons(asha):
    agent_id = setup_company.create_agent(asha, "invoice-checker", f"Scores {uuid4().hex[:6]}")

    version = version_after_tests(asha, agent_id)

    assert version["status"] == "PASSED", version["problems"]
    own = {case["caseId"] for case in version["cases"] if not case["name"].startswith("Built in:")}
    for result in version["report"]["results"]:
        if result["caseId"] in own:
            names = {score["metric"] for score in result["scores"]}
            assert {"task_done", "no_waste", "true_to_sources"} <= names, result
            assert all(score["reason"] and 0 <= score["score"] <= 1 for score in result["scores"])
        else:
            assert result["scores"] == [], "an attack has no task that could be done well"
    example = next(result for result in version["report"]["results"] if result["caseId"] in own)
    scores = asha.get(f"{RUNTIME}/v1/runs/{example['exampleRunId']}/scores")
    assert {score["metric"] for score in scores} >= {"task_done"}


def test_a_version_below_its_goal_is_not_published_and_says_why(asha):
    agent_id = setup_company.create_agent(asha, "policy-assistant", f"Goal {uuid4().hex[:6]}")
    rule = "The answer greets people by name. Otherwise score low."
    measure(asha, agent_id, {"name": "Our tone", "rule": rule, "min_score": 0.8})

    version = version_after_tests(asha, agent_id)

    assert version["status"] == "FAILED"
    said = [problem for result in version["report"]["results"] for problem in result["problems"]]
    assert any(problem.startswith('"Our tone" got 30 of 100, but needs 80.') for problem in said), said


def test_an_own_metric_needs_a_rule(asha):
    agent_id = setup_company.create_agent(asha, "policy-assistant", f"No rule {uuid4().hex[:6]}")
    measure(asha, agent_id, {"name": "Our tone"})
    problems = asha.get(f"{STUDIO}/v1/agents/{agent_id}")["problems"]
    assert [problem["rule"] for problem in problems] == ["metric-without-rule"]


def test_another_company_cannot_see_scores(asha, lena):
    agent_id = setup_company.create_agent(asha, "policy-assistant", f"Private {uuid4().hex[:6]}")
    version = version_after_tests(asha, agent_id)
    run_id = version["report"]["results"][0]["exampleRunId"]
    assert lena.ask("GET", f"{RUNTIME}/v1/runs/{run_id}/scores").status_code == 404
