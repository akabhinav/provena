"""Starts many runs at once and says how long people would wait: python load.py [runs]

Run "make demo-data" first. It uses the simulated model, so it measures the platform and not a provider.
"""

import sys
import time
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime

from people import RUNTIME, STUDIO, person, run_agent, wait_for

QUESTION = "How many days of paid leave each year?"


def main(count: int) -> None:
    asha = person("asha")
    agents = {agent["shortName"]: agent["agentId"] for agent in asha.get(f"{STUDIO}/v1/agents")}
    agent_id = agents["policy-assistant"]
    start = time.monotonic()
    with ThreadPoolExecutor(20) as pool:
        ids = set(pool.map(lambda _: run_agent(asha, agent_id, QUESTION), range(count)))
    accepted = time.monotonic() - start

    def all_over() -> list[dict] | None:
        found = [run for run in asha.get(f"{RUNTIME}/v1/runs?agentId={agent_id}&limit=200") if run["runId"] in ids]
        return found if len(found) == count and all(run["finishedAt"] for run in found) else None

    runs = wait_for(all_over, 300)
    whole = time.monotonic() - start
    waits = sorted(_seconds(run) for run in runs)
    good = sum(run["status"] == "FINISHED" for run in runs)
    print(f"{count} runs accepted in {accepted:.1f} s, all over after {whole:.1f} s, {good} finished well")
    print(f"From question to answer: half within {waits[count // 2]:.1f} s, 95% within {waits[int(count * 0.95)]:.1f} s")


def _seconds(run: dict) -> float:
    return (datetime.fromisoformat(run["finishedAt"]) - datetime.fromisoformat(run["createdAt"])).total_seconds()


if __name__ == "__main__":
    main(min(int(sys.argv[1]) if len(sys.argv) > 1 else 100, 200))
