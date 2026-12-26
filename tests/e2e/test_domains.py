"""Agents of all ten domains, from the first word to what really happened in the apps."""

import json

import pytest
import setup_company
from people import RUNTIME, STUDIO, decide, done_in_business, run_agent, wait_for, wait_for_run

ENDED = ("FINISHED", "FAILED", "STOPPED")


def answer_all(who, run_id: str, verdict: str = "approved", **extra) -> dict:
    """Gives the same answer to each card of a run until the run has ended."""

    def look() -> dict | None:
        for card in who.get(f"{RUNTIME}/v1/approvals"):
            if card["runId"] == run_id:
                assert decide(who, card, verdict, **extra).is_success
        run = who.get(f"{RUNTIME}/v1/runs/{run_id}")
        return run if run["run"]["status"] in ENDED else None

    return wait_for(look)


# Agent, input, a tool that must really have run (or none), its values, and words of the answer
GOOD = [
    ("leave-checker", "Check leave request LR-1", "leave_requests.approve", {"days": 5}, "Done"),
    ("payroll-check", {"month": "2026-12"}, "payslips.hold", {"payslip_id": "PS-2"}, "2 payslips are held"),
    ("salary-advance", "Check salary advance SA-1", "salary_advances.pay", {"amount": 12000}, "Done"),
    ("access-request", "Check access request AR-1", "access.grant", {"system": "reports"}, "Done"),
    ("employee-exit", {"employee_id": "EMP-3", "last_day": "2027-01-31"}, "accounts.close", {"employee_id": "EMP-3"}, "closed"),
    ("purchase-request", "Check purchase request PR-1", "purchase_orders.create", {"supplier": "Kaveri Furniture"}, "84000"),
    ("quote-comparison", {"request_id": "PR-1"}, None, {}, "Kaveri Furniture"),
    ("refund-agent", "Handle ticket TK-1", "refunds.create", {"amount": 2400}, "Done"),
    ("ticket-sorter", {"ticket_id": "TK-2"}, "messages.send", {"to": "support-lead@example.com"}, "urgent"),
    ("lead-qualifier", {"lead_id": "LD-1"}, "leads.assign", {"lead_id": "LD-1"}, "good lead"),
    ("discount-checker", "Check the discount of deal DL-1", "deals.set_discount", {"percent": 8}, "Done"),
    ("contract-review", "Review contract CT-1", "contracts.add_note", {"contract_id": "CT-1"}, "unlimited liability"),
    ("campaign-guard", {}, "campaigns.pause", {"campaign_id": "CP-2"}, "2 campaigns"),
    ("post-checker", "Check post PT-1", "posts.publish", {"post_id": "PT-1"}, "Done"),
    ("stock-reorder", {}, "stock.reorder", {"sku": "TAPE", "quantity": 200}, "3 items"),
    ("invoice-round", {}, None, {}, "I checked 2 invoices"),
]


@pytest.mark.parametrize(("agent", "task", "tool", "values", "words"), GOOD, ids=[case[0] for case in GOOD])
def test_the_agent_does_its_job_after_a_person_said_yes(asha, meera, agents, agent, task, tool, values, words):
    before = len(done_in_business(tool)) if tool else 0
    text = task if isinstance(task, str) else json.dumps(task)
    run = answer_all(meera, run_agent(asha, agents[agent], text))
    assert run["run"]["status"] == "FINISHED", run
    assert words in run["answer"], run
    if tool:
        new = done_in_business(tool)[before:]
        assert any(values.items() <= action.items() for action in new), new


BAD = [
    ("leave-checker", "Check leave request LR-2", "leave_requests.approve", "2 days left"),
    ("salary-advance", "Check salary advance SA-2", "salary_advances.pay", "20000"),
    ("access-request", "Check access request AR-2", "access.grant", "may not use payroll"),
    ("purchase-request", "Check purchase request PR-2", "purchase_orders.create", "No quote fits"),
    ("refund-agent", "Handle ticket TK-2", "refunds.create", "cannot be refunded"),
    ("discount-checker", "Check the discount of deal DL-2", "deals.set_discount", "highest discount is 10"),
    ("post-checker", "Check post PT-2", "posts.publish", "Nobody can prove"),
    ("lead-qualifier", {"lead_id": "LD-2"}, "leads.assign", "closed"),
]


@pytest.mark.parametrize(("agent", "task", "tool", "words"), BAD, ids=[case[0] for case in BAD])
def test_the_agent_does_not_act_when_the_records_say_no(asha, meera, agents, agent, task, tool, words):
    before = len(done_in_business(tool))
    text = task if isinstance(task, str) else json.dumps(task)
    run = answer_all(meera, run_agent(asha, agents[agent], text))
    assert run["run"]["status"] == "FINISHED", run
    assert words in run["answer"], run
    assert len(done_in_business(tool)) == before


def test_onboarding_waits_for_its_week_and_can_be_stopped(asha, meera, agents):
    run_id = run_agent(asha, agents["new-hire-onboarding"], '{"employee_id": "EMP-1"}')
    waiting: list[dict] = []

    def look() -> bool:
        for card in meera.get(f"{RUNTIME}/v1/approvals"):
            if card["runId"] == run_id:
                assert decide(meera, card, "approved").is_success
        waiting[:] = [step for step in asha.get(f"{RUNTIME}/v1/runs/{run_id}")["steps"] if step["kind"] == "WAIT"]
        return bool(waiting)

    wait_for(look)
    assert waiting[0]["title"].startswith("Waits until")
    assert any(action["employee_id"] == "EMP-1" for action in done_in_business("payroll.enroll"))
    asha.post(f"{RUNTIME}/v1/runs/{run_id}/stop")
    assert wait_for_run(asha, run_id)["run"]["status"] == "STOPPED"


def test_when_a_manager_says_no_the_exit_takes_its_other_way(asha, meera, agents):
    before = len(done_in_business("accounts.close"))
    run_id = run_agent(asha, agents["employee-exit"], '{"employee_id": "EMP-2", "last_day": "2027-02-28"}')
    run = answer_all(meera, run_id, "rejected", comment="She stays")
    assert "Not everything is closed" in run["answer"], run
    assert "She stays" in run["answer"]
    assert len(done_in_business("accounts.close")) == before


def test_every_domain_offers_agents_to_start_from(asha):
    domains = {template["domain"] for template in asha.get(f"{STUDIO}/v1/templates")}
    assert len(domains) == 10


def test_an_agent_that_needs_nothing_goes_live_at_once(lena):
    ready = [each for each in lena.get(f"{STUDIO}/v1/templates") if setup_company.works_at_once(each)]
    assert len(ready) >= 50
    chosen = next(template for template in ready if template["id"] == "payslip-explainer")
    agent_id = setup_company.agent_named(lena, "payslip-explainer", chosen["id"], chosen["title"])
    run = wait_for_run(lena, run_agent(lena, agent_id, "Basic 40000, Net 40000"))
    assert run["run"]["status"] == "FINISHED"
