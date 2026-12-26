"""Short rules of an agent: a second model reads each answer before a person does."""

from uuid import uuid4

import setup_company
from people import STUDIO, wait_for_run

QUESTION = "How many days of paid leave do I have each year?"


def ask_with(asha, **rules) -> dict:
    agent_id = setup_company.create_agent(asha, "policy-assistant", f"Careful {uuid4().hex[:6]}")
    view = asha.get(f"{STUDIO}/v1/agents/{agent_id}")
    guardrails = {"input": [], "output": ["answer-check"]} | rules
    spec = view["draft"] | {"guardrails": guardrails}
    asha.put(f"{STUDIO}/v1/agents/{agent_id}/draft", {"revision": view["revision"], "spec": spec})
    talk = {"input": QUESTION, "conversationId": str(uuid4())}
    started = asha.post(f"{STUDIO}/v1/agents/{agent_id}/draft/runs", talk)
    return wait_for_run(asha, started["runId"])


def checks_in(run: dict) -> list[str]:
    return [step["status"] for step in run["steps"] if step["title"] == "Checked the answer"]


def test_a_good_answer_goes_out_after_the_check(asha):
    run = ask_with(asha, never=['Write the word "salary"'], always=["Be friendly"])
    assert run["run"]["status"] == "FINISHED"
    assert checks_in(run) == ["finished"]
    [step] = [step for step in run["steps"] if step["title"] == "Checked the answer"]
    assert step["cost"] >= 0


def test_an_answer_against_a_rule_is_written_again(asha):
    run = ask_with(asha, never=['Write the word "leave"'])
    assert checks_in(run) == ["needs repair", "finished"]
    assert run["run"]["status"] == "FINISHED" and "leave" not in run["answer"].lower()


def test_after_two_bad_answers_nothing_goes_out(asha):
    run = ask_with(asha, never=['Write "o"'])
    assert checks_in(run) == ["needs repair", "needs repair"]
    assert run["run"]["status"] == "FAILED" and run["answer"] is None


def test_without_the_check_the_rules_are_only_part_of_the_prompt(asha):
    run = ask_with(asha, output=[], never=['Write the word "leave"'])
    assert run["run"]["status"] == "FINISHED" and checks_in(run) == []
