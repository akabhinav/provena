"""Agents that work in a sandbox, from start to end: with code, with a browser and with a program of their own."""

import json
from uuid import uuid4

from people import BUSINESS_ADDRESS, RUNTIME, agent_message, call_as_agent, card_of, decide, open_to_agents, run_agent, wait_for_run

SALES = "What is the average of these sales, and which month was the best?\nmonth,sales\nJan,120\nFeb,150\nMar,90\nApr,180"


def finish(who, run_id: str) -> dict:
    run = wait_for_run(who, run_id, seconds=90)
    assert run["run"]["status"] == "FINISHED", run
    return run


def say(who, agent_id: str, text: str) -> str:
    return finish(who, run_agent(who, agent_id, text))["answer"]


def test_a_code_agent_calculates_in_a_sandbox(asha, agents):
    run = finish(asha, run_agent(asha, agents["sales-analyst"], SALES))
    assert run["answer"] == "The average is 135.0, and the best month was Apr."


def test_a_browser_agent_reads_a_page_after_a_person_agreed(asha, meera, agents):
    task = f"Where is shipment SH-7? Use {BUSINESS_ADDRESS}/tracking"
    run_id = run_agent(asha, agents["tracking-checker"], task)
    assert decide(meera, card_of(meera, run_id), "approved").is_success
    assert "SH-7 is in Nagpur" in finish(asha, run_id)["answer"]


def test_a_browser_agent_cannot_open_other_sites(asha, meera, agents):
    run_id = run_agent(asha, agents["tracking-checker"], "Where is shipment SH-7? Use https://example.com/tracking")
    assert decide(meera, card_of(meera, run_id), "approved").is_success
    assert "could not find it" in finish(asha, run_id)["answer"]


def test_a_program_of_your_own_uses_our_tools_and_models(asha, agents):
    run = finish(asha, run_agent(asha, agents["reorder-planner"], json.dumps({"budget": 4000})))
    answer = run["answer"]
    assert "Order Small box, Tape for 3800 INR" in answer, answer
    assert "Please order Small box, Tape today." in answer, answer
    # The program asked the model itself, and the run still shows what that used.
    assert run["run"]["tokens"] > 0 and run["run"]["cost"] > 0, run["run"]
    assert sum(step["tokens"] for step in run["steps"]) == run["run"]["tokens"]


def test_each_kind_of_memory_works_in_its_own_example(asha, meera, agents):
    word = "".join(chr(ord("g") + int(digit, 16)) for digit in uuid4().hex[:10]).title()
    say(asha, agents["customer-agreements"], f"Remember that {word} pays after 45 days.")
    assert "45 days" in say(asha, agents["customer-agreements"], f"What did we agree with {word}?")

    say(asha, agents["reply-writer"], "Next time, always say sorry first.")
    assert say(asha, agents["reply-writer"], "Write a reply: my parcel is late.").startswith("We are sorry.")

    say(asha, agents["personal-briefing"], "I like my briefing in three short lines.")
    assert "three short lines" in say(asha, agents["personal-briefing"], "Give me my briefing.")
    assert "three short lines" not in say(meera, agents["personal-briefing"], "Give me my briefing.")

    say(asha, agents["repair-desk"], f"The printer {word} shows E42. A new belt fixed it.")
    assert "A new belt" in say(asha, agents["repair-desk"], f"The printer {word} shows E42 again. What helped?")


def test_one_agent_knows_what_another_one_found(dev, asha, agents):
    with open_to_agents(dev, agents["delay-watcher"]) as channel:
        task = agent_message("Check now.", str(uuid4()))
        found = call_as_agent(channel, "SendMessage", task).json()["result"]["task"]
        assert found["status"]["state"] == "TASK_STATE_COMPLETED", found
    assert "3 days late" in say(asha, agents["delivery-helper"], "Is a shipment late for Asha Traders?")
