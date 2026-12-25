"""A trial: the agent works through old cases next to what people did, and changes nothing."""

from people import RUNTIME, payments_for, wait_for

LATE = 90


def start_trial(who, agent_id: str, *cases: tuple[str, str]) -> str:
    body = {"name": "March", "cases": [{"input": text, "peopleDid": did} for text, did in cases]}
    return who.post(f"{RUNTIME}/v1/agents/{agent_id}/trials", body)["trialId"]


def finished_trial(who, trial_id: str) -> list[dict]:
    def look() -> list[dict] | None:
        cases = who.get(f"{RUNTIME}/v1/trials/{trial_id}")["cases"]
        return cases if all(case["verdict"] for case in cases) else None

    return wait_for(look, LATE)


def test_a_trial_shows_what_the_agent_would_have_done_and_pays_nothing(asha, agents, invoice):
    paid_before = len(payments_for(invoice))
    trial_id = start_trial(
        asha,
        agents["invoice-checker"],
        (f"Check invoice {invoice}", "Paid it"),
        ("Check invoice INV-1002", "Paid it by mistake"),
        ("Check invoice INV-1003", "Paid it after a call with the supplier"),
    )
    good, wrong, large = finished_trial(asha, trial_id)

    assert good["verdict"] == "SAME", good
    assert [(action["tool"], action["wouldAsk"]) for action in good["actions"]] == [("payments.schedule", False)]
    assert wrong["verdict"] == "DIFFERENT" and wrong["actions"] == [], wrong
    assert large["actions"][0]["wouldAsk"], "it is above the limit of the agent"
    assert good["run"]["cost"] > 0
    assert len(payments_for(invoice)) == paid_before
    assert all(card["runId"] != large["run"]["runId"] for card in asha.get(f"{RUNTIME}/v1/approvals"))


def test_a_person_has_the_last_word_and_the_monitor_shows_no_trials(asha, agents):
    trial_id = start_trial(asha, agents["invoice-checker"], ("Check invoice INV-1002", "Paid it by mistake"))
    run_id = finished_trial(asha, trial_id)[0]["run"]["runId"]

    asha.put(f"{RUNTIME}/v1/trial-cases/{run_id}/verdict", {"verdict": "AGENT_BETTER"})

    case = finished_trial(asha, trial_id)[0]
    assert (case["verdict"], case["decidedBy"]) == ("AGENT_BETTER", "Asha Rao")
    assert run_id not in [run["runId"] for run in asha.get(f"{RUNTIME}/v1/runs?limit=200")]


def test_another_company_cannot_see_a_trial(asha, agents, lena):
    trial_id = start_trial(asha, agents["invoice-checker"], ("Check invoice INV-1002", "Did not pay"))
    assert lena.ask("GET", f"{RUNTIME}/v1/trials/{trial_id}").status_code == 404
