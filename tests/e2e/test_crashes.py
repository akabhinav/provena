"""The promise about crashes: a run goes on where it stopped, and nothing happens twice."""

import subprocess
import sys
from pathlib import Path

import pytest
from people import MODEL_SIMULATOR, card_of, decide, http, payments_for, run_agent, wait_for_run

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
