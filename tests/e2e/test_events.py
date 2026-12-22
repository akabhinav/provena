"""The promise about events: a message that arrives a hundred times starts one run."""

import hashlib
import hmac
import json
import time
from concurrent.futures import ThreadPoolExecutor
from uuid import uuid4

from people import RUNTIME, http, run_agent, wait_for_run


def test_the_same_request_a_hundred_times_starts_one_run(asha, agents):
    asha.headers()
    key = str(uuid4())
    with ThreadPoolExecutor(20) as pool:
        ask = lambda _: run_agent(asha, agents["policy-assistant"], "How many days of paid leave each year?", key)  # noqa: E731
        runs = set(pool.map(ask, range(100)))
    assert len(runs) == 1


def test_a_webhook_a_hundred_times_starts_one_run(dev, agents):
    new = {"agentId": agents["invoice-workflow"], "kind": "WEBHOOK", "name": f"Invoices {uuid4()}"}
    channel = dev.post(f"{RUNTIME}/v1/channels", new)
    address = f"{RUNTIME}{channel['path']}"
    body = json.dumps({"invoice_id": "INV-1001"})

    def send(event_id: str, secret: str) -> int:
        now = str(int(time.time()))
        signature = hmac.new(secret.encode(), f"{now}.{event_id}.{body}".encode(), hashlib.sha256).hexdigest()
        headers = {
            "X-Provena-Time": now,
            "X-Provena-Signature": f"sha256={signature}",
            "X-Event-Id": event_id,
            "Content-Type": "application/json",
        }
        return http.post(address, content=body, headers=headers).status_code

    try:
        assert send("forged", "not the secret") == 403
        with ThreadPoolExecutor(20) as pool:
            codes = set(pool.map(lambda _: send("event-1", channel["secret"]), range(100)))
        assert codes == {200} or codes == {202}, codes
        runs = dev.get(f"{RUNTIME}/v1/runs?agentId={agents['invoice-workflow']}&limit=200")
        mine = [run for run in runs if run["origin"] == "WEBHOOK" and run["createdAt"] > _minute_ago()]
        assert len(mine) == 1, mine
        assert "matches its order" in wait_for_run(dev, mine[0]["runId"])["answer"]
    finally:
        dev.ask("DELETE", f"{RUNTIME}/v1/channels/{channel['channelId']}")


def _minute_ago() -> str:
    return time.strftime("%Y-%m-%dT%H:%M:%S", time.gmtime(time.time() - 20))
