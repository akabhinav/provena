"""People who use Provena through its public addresses."""

import os
import time
from collections.abc import Callable, Iterator
from contextlib import contextmanager
from functools import cache
from uuid import uuid4

import httpx

STUDIO = "http://localhost:8080"
RUNTIME = "http://localhost:8081"
TOOLS = "http://localhost:8082"
MODELS = "http://localhost:8083"
KNOWLEDGE = "http://localhost:8084"
SANDBOX = "http://localhost:8085"
MODEL_SIMULATOR = "http://localhost:9100"
FINANCE_SIMULATOR = "http://localhost:9200"
BUSINESS_SIMULATOR = "http://localhost:9300"
# How the tool gateway reaches the same app. In containers that is another name.
FINANCE_ADDRESS = os.environ.get("FINANCE_ADDRESS", FINANCE_SIMULATOR)
BUSINESS_ADDRESS = os.environ.get("BUSINESS_ADDRESS", BUSINESS_SIMULATOR)
SIGN_IN = "http://localhost:8180/realms/provena/protocol/openid-connect/token"
http = httpx.Client(timeout=60, trust_env=False)


class Person:
    """Someone with an account. The password is the same for all local accounts."""

    def __init__(self, name: str) -> None:
        self.name = name
        self._token = ""
        self._ends_at = 0.0

    def headers(self) -> dict:
        if time.time() > self._ends_at - 30:
            form = {"grant_type": "password", "client_id": "local-tests", "username": self.name, "password": "provena"}
            answer = http.post(SIGN_IN, data=form).raise_for_status().json()
            self._token, self._ends_at = answer["access_token"], time.time() + answer["expires_in"]
        return {"Authorization": f"Bearer {self._token}"}

    def ask(self, method: str, address: str, body: object = None, **options) -> httpx.Response:
        headers = self.headers() | options.pop("headers", {})
        return http.request(method, address, json=body, headers=headers, **options)

    def get(self, address: str):
        return self._good(self.ask("GET", address))

    def post(self, address: str, body: object = None, **options):
        return self._good(self.ask("POST", address, body, **options))

    def put(self, address: str, body: object):
        return self._good(self.ask("PUT", address, body))

    def _good(self, answer: httpx.Response):
        assert answer.is_success, f"{answer.request.method} {answer.request.url}: {answer.status_code} {answer.text}"
        return answer.json() if answer.content else None


@cache
def person(name: str) -> Person:
    return Person(name)


def wait_for[T](look: Callable[[], T], seconds: float = 60) -> T:
    """Looks again and again until there is something."""
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        found = look()
        if found:
            return found
        time.sleep(0.25)
    raise AssertionError(f"Nothing happened within {seconds} seconds")


def run_agent(who: Person, agent_id: str, text: str, key: str | None = None) -> str:
    headers = {"Idempotency-Key": key or f"{agent_id}-{time.time_ns()}"}
    return who.post(f"{RUNTIME}/v1/runs", {"agentId": agent_id, "input": text}, headers=headers)["runId"]


def wait_for_run(who: Person, run_id: str, *statuses: str, seconds: float = 60) -> dict:
    wanted = statuses or ("FINISHED", "FAILED", "STOPPED")

    def look() -> dict | None:
        run = who.get(f"{RUNTIME}/v1/runs/{run_id}")
        return run if run["run"]["status"] in wanted else None

    return wait_for(look, seconds)


def card_of(who: Person, run_id: str, other_than: str = "") -> dict:
    def look() -> dict | None:
        waiting = [card for card in who.get(f"{RUNTIME}/v1/approvals") if card["runId"] == run_id]
        return next((card for card in waiting if card["approvalId"] != other_than), None)

    return wait_for(look)


def decide(who: Person, card: dict, verdict: str, **extra) -> httpx.Response:
    address = f"{RUNTIME}/v1/approvals/{card['approvalId']}/decision"
    return who.ask("POST", address, {"verdict": verdict} | extra)


def payments_for(invoice_id: str) -> list[dict]:
    """What really happened in the finance app."""
    paid = http.get(f"{FINANCE_SIMULATOR}/payments").json()
    return [payment for payment in paid if payment["invoice_id"] == invoice_id]


def done_in_business(tool: str) -> list[dict]:
    """What really happened in the practice app."""
    return [action for action in http.get(f"{BUSINESS_SIMULATOR}/done").json() if action["tool"] == tool]


def call_as_agent(channel: dict, method: str, params: dict, secret: str | None = None) -> httpx.Response:
    """An agent of another platform talks to one of ours."""
    headers = {"Authorization": f"Bearer {secret or channel['secret']}", "A2A-Version": "1.0"}
    body = {"jsonrpc": "2.0", "id": 1, "method": method, "params": params}
    return http.post(f"{RUNTIME}{channel['path']}/a2a", json=body, headers=headers)


def agent_message(text: str, message_id: str) -> dict:
    return {"message": {"messageId": message_id, "role": "ROLE_USER", "parts": [{"text": text}]}}


@contextmanager
def open_to_agents(admin: Person, agent_id: str) -> Iterator[dict]:
    """A channel for agents of other platforms. No person starts these runs, so what they learn belongs to all."""
    channel = admin.post(f"{RUNTIME}/v1/channels", {"agentId": agent_id, "kind": "A2A", "name": f"Door {uuid4()}"})
    try:
        yield channel
    finally:
        admin.ask("DELETE", f"{RUNTIME}/v1/channels/{channel['channelId']}")
