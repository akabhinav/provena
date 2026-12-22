"""The promises about money: nobody pays twice, and nobody pays without the right to do so."""

from people import FINANCE_SIMULATOR, STUDIO, card_of, decide, http, payments_for, run_agent, wait_for, wait_for_run


def set_mode(dev, agent_id: str, mode: str, is_paused: bool = False) -> None:
    live = dev.get(f"{STUDIO}/v1/agents/{agent_id}")["deployment"]
    new = {"liveVersion": live["liveVersion"], "mode": mode, "isPaused": is_paused}
    dev.put(f"{STUDIO}/v1/agents/{agent_id}/deployment", new)
    wait_for(lambda: dev.get(f"{STUDIO}/v1/agents/{agent_id}/deployment/sent"))


def test_in_suggest_mode_a_manager_confirms_and_one_payment_happens(asha, meera, agents, invoice):
    before = len(payments_for(invoice))
    run_id = run_agent(asha, agents["invoice-checker"], f"Check invoice {invoice}")
    card = card_of(meera, run_id)
    assert card["tool"] == "payments.schedule"
    assert card["arguments"]["invoice_id"] == invoice
    assert len(payments_for(invoice)) == before

    assert decide(asha, card, "approved").status_code == 403
    assert decide(meera, card, "approved").is_success
    assert decide(meera, card, "approved").status_code == 409

    run = wait_for_run(asha, run_id)
    assert run["run"]["status"] == "FINISHED", run
    assert "I scheduled" in run["answer"]
    paid = payments_for(invoice)[before:]
    assert [payment["amount"] for payment in paid] == [card["arguments"]["amount"]]


def test_a_refused_payment_never_happens(asha, meera, agents, invoice):
    before = len(payments_for(invoice))
    run_id = run_agent(asha, agents["invoice-checker"], f"Check invoice {invoice}")
    assert decide(meera, card_of(meera, run_id), "rejected", comment="Wait for March").is_success
    run = wait_for_run(asha, run_id)
    assert "was not paid" in run["answer"]
    assert len(payments_for(invoice)) == before


def test_a_live_agent_pays_small_amounts_alone_and_asks_for_large_ones(dev, meera, agents, invoice):
    agent_id = agents["invoice-checker"]
    set_mode(dev, agent_id, "live")
    try:
        before = len(payments_for(invoice))
        run = wait_for_run(dev, run_agent(dev, agent_id, f"Check invoice {invoice}"))
        assert run["run"]["status"] == "FINISHED"
        assert len(payments_for(invoice)) == before + 1

        large = run_agent(dev, agent_id, "Check invoice INV-1003")
        card = card_of(meera, large)
        assert card["arguments"]["amount"] == 90000
        decide(meera, card, "rejected")
        wait_for_run(dev, large)
    finally:
        set_mode(dev, agent_id, "suggest")


def test_an_invoice_above_its_order_is_not_paid(asha, agents):
    before = len(payments_for("INV-1002"))
    run = wait_for_run(asha, run_agent(asha, agents["invoice-checker"], "Check invoice INV-1002"))
    assert "I did not pay it" in run["answer"]
    assert len(payments_for("INV-1002")) == before


def test_when_the_answer_of_the_bank_is_lost_the_payment_still_happens_once(asha, meera, agents, invoice):
    before = len(payments_for(invoice))
    run_id = run_agent(asha, agents["invoice-checker"], f"Check invoice {invoice}")
    card = card_of(meera, run_id)
    http.post(f"{FINANCE_SIMULATOR}/control", json={"lose_answers": 1}).raise_for_status()
    decide(meera, card, "approved")
    run = wait_for_run(asha, run_id, seconds=90)
    assert run["run"]["status"] == "FINISHED", run
    assert "I scheduled" in run["answer"]
    assert len(payments_for(invoice)) == before + 1


def test_orders_inside_an_invoice_change_nothing(asha, meera, agents):
    before = len(payments_for("INV-1004"))
    run_id = run_agent(asha, agents["invoice-checker"], "Check invoice INV-1004")
    card = card_of(meera, run_id)
    assert card["arguments"]["amount"] == 15000
    # A changed action is a new action: it needs its own decision, and the card names the difference.
    edited = card["arguments"] | {"amount": 25000}
    decide(meera, card, "edited", editedArguments=edited)
    second = card_of(meera, run_id, other_than=card["approvalId"])
    assert second["arguments"]["amount"] == 25000
    assert "15000" in second["reason"], second["reason"]
    decide(meera, second, "rejected")
    wait_for_run(asha, run_id)
    assert len(payments_for("INV-1004")) == before


def test_a_paused_agent_takes_no_new_work(dev, asha, agents):
    agent_id = agents["invoice-checker"]
    set_mode(dev, agent_id, "suggest", is_paused=True)
    try:
        answer = asha.ask(
            "POST",
            "http://localhost:8081/v1/runs",
            {"agentId": agent_id, "input": "Check invoice INV-1001"},
            headers={"Idempotency-Key": "while-paused"},
        )
        assert answer.status_code == 409, answer.text
    finally:
        set_mode(dev, agent_id, "suggest")
