"""The promise about crashes: a run goes on where it stopped, and nothing happens twice."""

import subprocess
import sys
from pathlib import Path

import pytest
from people import MODEL_SIMULATOR, RUNTIME, card_of, decide, http, payments_for, run_agent, wait_for, wait_for_run

LOCAL = Path(__file__).parents[2] / "tools/local.py"


def local(command: str, *names: str) -> None:
    subprocess.run([sys.executable, str(LOCAL), command, *names], check=True, capture_output=True, timeout=150)


@pytest.mark.parametrize("service", ["agent-runtime", "tool-gateway"])
def test_a_run_survives_a_killed_service(asha, meera, agents, invoice, service):
    before = len(payments_for(invoice))
    http.post(f"{MODEL_SIMULATOR}/control", json={"slow": 1}).raise_for_status()
    run_id = run_agent(asha, agents["invoice-checker"], f"Check invoice {invoice}")
    wait_for_run(asha, run_id, "RUNNING")
    local("crash", service)
    local("start", service)
    decide(meera, card_of(meera, run_id), "approved")
    local("crash", service)
    local("start", service)
    run = wait_for_run(asha, run_id, seconds=120)
    assert run["run"]["status"] == "FINISHED", run
    assert len(payments_for(invoice)) == before + 1


def test_agents_that_talk_go_on_after_a_crash_and_say_nothing_twice(asha, agents):
    """BIG-2 is declined before any action needs a person, so only the talk is tested here."""
    http.post(f"{MODEL_SIMULATOR}/control", json={"slow": 0.5}).raise_for_status()
    run_id = run_agent(asha, agents["large-order"], '{"request_id": "BIG-2"}')

    def messages() -> list[dict]:
        return asha.get(f"{RUNTIME}/v1/runs/{run_id}/messages")

    # The chain of questions is open now: delivery asks stock, stock asks production.
    wait_for(lambda: any(message["from"] == "stock-planner" for message in messages()))
    local("crash", "agent-runtime")
    local("start", "agent-runtime")
    wait_for(lambda: any(message["to"] == "customer-writer" for message in messages()), 120)
    asked = [(message["from"], message["to"], message["text"]) for message in messages()]
    assert len(asked) == len(set(asked))
    may_ask_again = ("customer-writer", "contract-writer", "price-negotiator", "cost-accountant")
    checked = [message for message in messages() if message["to"] not in may_ask_again]
    assert all(message["status"] == "ANSWERED" for message in checked), checked
    asha.post(f"{RUNTIME}/v1/runs/{run_id}/stop")
    assert wait_for_run(asha, run_id)["run"]["status"] == "STOPPED"
