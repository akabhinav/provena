"""What the agents are worth, and the report for an auditor."""

import datetime

from people import RUNTIME, TOOLS, card_of, decide, run_agent, wait_for_run


def value_of(who, agent_id: str) -> dict:
    values = who.get(f"{RUNTIME}/v1/value?days=30")
    return next(value for value in values if value["work"]["agentId"] == agent_id)


def test_saved_time_and_money_come_from_the_numbers_of_a_manager(asha, meera, agents):
    agent_id = agents["policy-assistant"]
    wait_for_run(asha, run_agent(asha, agent_id, "How many days of holiday do I have?"), "FINISHED")
    numbers = {"minutesPerCase": 6, "minutesPerApproval": 0, "costPerHour": 600, "currency": "INR"}

    meera.put(f"{RUNTIME}/v1/agents/{agent_id}/work-by-hand", numbers)

    value = value_of(asha, agent_id)
    assert value["byHand"]["minutesPerCase"] == 6
    assert value["saved"]["hours"] == round(value["work"]["cases"] / 10, 1)
    assert abs(value["saved"]["money"] - (value["work"]["cases"] * 60 - value["work"]["modelCost"])) < 0.01


def test_a_builder_cannot_make_an_agent_look_better(asha, agents):
    numbers = {"minutesPerCase": 600, "minutesPerApproval": 0, "costPerHour": 600, "currency": "INR"}
    answer = asha.ask("PUT", f"{RUNTIME}/v1/agents/{agents['policy-assistant']}/work-by-hand", numbers)
    assert answer.status_code == 403


def test_the_report_shows_who_decided_and_what_was_done(asha, meera, dev, lena, agents):
    run_id = run_agent(asha, agents["invoice-checker"], "Check invoice INV-1003")
    decide(meera, card_of(meera, run_id), "rejected", comment="Not this month")
    wait_for_run(asha, run_id, "FINISHED")
    today = datetime.datetime.now(datetime.UTC).date()
    days = f"from={today}&to={today}"

    decided = dev.get(f"{RUNTIME}/v1/approvals/decided?{days}")
    mine = next(one["approval"] for one in decided if one["approval"]["runId"] == run_id)

    assert (mine["verdict"], mine["comment"]) == ("rejected", "Not this month")
    assert meera.ask("GET", f"{RUNTIME}/v1/approvals/decided?{days}").status_code == 403
    assert run_id not in [one["approval"]["runId"] for one in lena.get(f"{RUNTIME}/v1/approvals/decided?{days}")]
    sent = [event for event in dev.get(f"{TOOLS}/v1/audit?{days}") if event["action"] == "tool.send"]
    assert run_id not in [event["details"]["runId"] for event in sent], "a refused payment is never sent"
