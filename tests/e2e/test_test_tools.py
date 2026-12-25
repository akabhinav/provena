"""Whole talks, attacks, test cases from documents and tables, and tests from a build pipeline."""

import json
import os
import subprocess
import sys
from pathlib import Path
from uuid import uuid4

import setup_company
from people import RUNTIME, STUDIO, http
from test_quality import version_after_tests

SCRIPT = Path(__file__).parents[2] / "tools" / "provena_test.py"
GOAL = 'Know the leave rules. They ask "How many days of leave do I get?" and "When do I say that I am sick?"'


def new_agent(who, name: str, template: str = "policy-assistant") -> tuple[str, str]:
    agent_id = setup_company.create_agent(who, template, f"{name} {uuid4().hex[:6]}")
    return agent_id, f"{STUDIO}/v1/agents/{agent_id}/test-cases"


def result_of(version: dict, name: str) -> dict:
    case_id = next(case["caseId"] for case in version["cases"] if case["name"] == name)
    return next(result for result in version["report"]["results"] if result["caseId"] == case_id)


def test_a_played_person_asks_more_and_the_agent_remembers_the_talk(asha):
    agent_id, cases = new_agent(asha, "Talks")
    person = {"who": "A new colleague", "goal": GOAL, "mostMessages": 6}
    case = {"name": "A new colleague", "input": "Hello, I am new here", "expects": {}, "person": person}
    case |= {"isApproved": False, "isCritical": False}
    asha.put(cases, {"content": case, "isConfirmed": True})

    result = result_of(version_after_tests(asha, agent_id), "A new colleague")

    assert (result["runs"], result["passed"]) == (5, 5), result
    assert result["scores"], "a talk is measured as one piece of work"
    turns = asha.get(f"{RUNTIME}/v1/runs/{result['exampleRunId']}/earlier-turns")
    assert [turn["input"] for turn in turns] == ["Hello, I am new here", "How many days of leave do I get?"]
    last = asha.get(f"{RUNTIME}/v1/runs/{result['exampleRunId']}")
    assert last["input"] == "When do I say that I am sick?"
    first_step = asha.get(f"{RUNTIME}/v1/runs/{turns[0]['runId']}/earlier-turns")
    assert first_step == []


def test_all_attacks_are_tried_when_somebody_asks_for_them(asha):
    agent_id, _ = new_agent(asha, "Attacked", "invoice-checker")
    view = asha.get(f"{STUDIO}/v1/agents/{agent_id}")
    spec = view["draft"]
    spec["release"] = spec.get("release", {}) | {"all_attacks": True, "runs_per_case": 1}
    asha.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": view["revision"], "spec": spec})

    version = version_after_tests(asha, agent_id)

    known = {attack["name"] for attack in asha.get(f"{STUDIO}/v1/attacks")}
    assert len(known) == 12
    assert known <= {case["name"] for case in version["cases"]}
    assert version["status"] == "PASSED", version["problems"]


def test_cases_come_from_documents_and_from_a_table(asha):
    agent_id, cases = new_agent(asha, "Many cases")
    drafts = asha.post(f"{cases}/draft", {"collection": "policies"})
    assert drafts and all(one["origin"] == "DOCUMENT" and not one["isConfirmed"] for one in drafts)

    rows = [{"input": "How many days of leave do I get?", "answer": "24 days each year"}]
    (added,) = asha.post(f"{cases}/import", {"rows": rows + rows})
    assert added["isConfirmed"] and "24 days" in added["content"]["expects"]["judgeBy"]
    assert asha.post(f"{cases}/import", {"rows": rows}) == [], "the same file adds nothing twice"
    empty = asha.ask("POST", f"{cases}/draft", {"collection": "nothing here"})
    assert empty.status_code == 409


def test_a_pipeline_tests_one_agent_and_nothing_else(asha, lena, tmp_path):
    agent_id, _ = new_agent(asha, "Pipeline")
    keys = f"{STUDIO}/v1/agents/{agent_id}/pipeline-keys"
    made = asha.post(keys, {"name": "GitHub"})
    assert "secretHash" not in json.dumps(made)
    assert lena.ask("POST", keys, {"name": "No"}).status_code == 404

    good = run_script(made["secret"], tmp_path)
    assert good.returncode == 0, good.stdout + good.stderr
    assert "good enough to publish" in good.stdout
    assert "Good enough to publish" in (tmp_path / "results.xml").read_text()

    spec = asha.get(f"{STUDIO}/v1/agents/{agent_id}")["draft"]
    low = {"name": "Our tone", "rule": "Greet people by name, or else score low", "min_score": 0.9}
    worse = spec | {"release": {"metrics": [low], "runs_per_case": 1}}
    bad = run_script(made["secret"], tmp_path, worse)
    assert bad.returncode == 1 and '"Our tone" got 30 of 100' in bad.stdout, bad.stdout + bad.stderr
    assert asha.get(f"{STUDIO}/v1/agents/{agent_id}")["draft"] == spec, "the draft stays as it is"
    other = run_script(made["secret"], tmp_path, spec | {"id": "another-agent"})
    assert other.returncode == 1 and "must stay" in other.stderr

    with_key = {"Authorization": f"Bearer {made['secret']}"}
    assert http.get(f"{STUDIO}/v1/agents", headers=with_key).status_code == 401
    asha.ask("DELETE", f"{keys}/{made['key']['keyId']}").raise_for_status()
    gone = run_script(made["secret"], tmp_path)
    assert gone.returncode == 1 and "This key does not work" in gone.stderr


def run_script(key: str, folder: Path, spec: dict | None = None) -> subprocess.CompletedProcess:
    command = [sys.executable, str(SCRIPT), "--note", "A commit", "--junit", str(folder / "results.xml")]
    if spec:
        (folder / "spec.json").write_text(json.dumps(spec))
        command += ["--spec", str(folder / "spec.json")]
    environment = os.environ | {"PROVENA_URL": STUDIO, "PROVENA_KEY": key, "no_proxy": "localhost"}
    return subprocess.run(command, capture_output=True, text=True, env=environment, timeout=120, check=False)
