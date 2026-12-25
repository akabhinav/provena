import time
from types import SimpleNamespace
from uuid import UUID

import jwt
import pytest
from conftest import KEYS
from cryptography.hazmat.primitives.asymmetric import rsa


@pytest.mark.parametrize(
    "changes",
    [
        {"aud": ["model-gateway"]},
        {"scope": "sandbox"},
        {"exp": 1},
        {"iss": "stranger"},
        {"sender": "tool-gateway"},
        {"signer": "tool-gateway"},
    ],
)
def test_a_token_that_was_not_made_for_us_is_refused(company, changes):
    from knowledge.platform import security

    if changes.get("iss"):
        security._user_keys.cache_clear()
    answer = company.client.get("/v1/collections", headers=company.headers("admin", **changes))
    assert answer.status_code == 401
    assert answer.json()["code"] == "sign_in"


def test_we_sign_our_own_calls_with_our_own_key(company):
    from knowledge.platform.security import issue_token, service_caller

    token = issue_token("model-gateway", service_caller(UUID(company.tenant_id)))
    key = KEYS["knowledge"].public_key()
    assert (
        jwt.decode(token, key, algorithms=["ES256"], audience="model-gateway")["scope"]
        == "internal"
    )
    assert jwt.get_unverified_header(token)["kid"] == "knowledge"


@pytest.mark.parametrize(("audience", "status"), [("provena", 200), ("holiday-planner", 401)])
def test_a_sign_in_token_for_another_app_is_refused(company, monkeypatch, audience, status):
    from knowledge.platform import security
    from knowledge.platform.settings import settings

    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    keys = SimpleNamespace(get_signing_key_from_jwt=lambda _: SimpleNamespace(key=key.public_key()))
    monkeypatch.setattr(security, "_user_keys", lambda: keys)
    claims = {
        "iss": settings().auth_issuer,
        "aud": audience,
        "sub": "asha",
        "tenant_id": company.tenant_id,
        "roles": ["admin"],
        "exp": int(time.time()) + 60,
    }
    token = jwt.encode(claims, key, algorithm="RS256")
    answer = company.client.get("/v1/collections", headers={"Authorization": f"Bearer {token}"})
    assert answer.status_code == status


def test_a_very_large_request_is_broken_off(company, monkeypatch):
    monkeypatch.setattr("knowledge.platform.body_limit.LARGEST_BODY", 1000)
    answer = company.client.post(
        "/v1/collections", json={"name": "x" * 2000}, headers=company.headers("admin")
    )
    assert answer.status_code == 413


def test_a_person_without_the_role_cannot_change_a_collection(company):
    answer = company.client.post(
        "/v1/collections", json={"name": "policies"}, headers=company.headers("viewer")
    )
    assert answer.status_code == 403
    assert "builder or admin" in answer.json()["message"]


def test_the_judge_gives_a_verdict_with_a_reason(company, model_gateway):
    model_gateway["verdicts"] = [{"reason": "It names no source", "isRight": False}]
    assert _judge(company).json() == {"isRight": False, "reason": "It names no source"}


def test_an_unclear_verdict_is_an_error_and_never_a_yes(company, model_gateway):
    model_gateway["verdicts"] = [None, {"reason": "Hm"}]
    assert _judge(company).status_code == 503


def test_every_metric_gets_points_and_a_reason(company, model_gateway):
    good = {"scores": [{"name": "task_done", "reason": "All was done", "points": 9}]}
    model_gateway["verdicts"] = [{"scores": []}, good]
    assert _score(company).json() == good, "an answer without the metric is asked for again"


def test_points_out_of_range_are_an_error(company, model_gateway):
    bad = {"scores": [{"name": "task_done", "reason": "Great", "points": 90}]}
    model_gateway["verdicts"] = [bad, bad]
    assert _score(company).status_code == 503


def test_admins_can_read_who_changed_what(company):
    company.create("policies")
    address = "/v1/audit?from=2020-01-01&to=2100-01-01"
    events = company.client.get(address, headers=company.headers("admin")).json()
    assert [event["action"] for event in events] == ["collection.create"]


def _judge(company):
    return company.client.post(
        "/internal/judge",
        json={"rule": "The answer names a source", "input": "Hi", "answer": "Hello"},
        headers=company.headers(),
    )


def _score(company):
    return company.client.post(
        "/internal/score",
        json={
            "metrics": [{"name": "task_done", "rule": "Was everything done?"}],
            "input": "Hi",
            "work": "No steps",
            "answer": "Hello",
        },
        headers=company.headers(),
    )


def test_a_played_person_says_something_or_is_done(company, model_gateway):
    talk = [{"isFromPerson": True, "text": "Hi"}, {"isFromPerson": False, "text": "Hello"}]
    question = {"who": "A new colleague", "goal": "Know the leave days", "talk": talk}
    said = {"isDone": False, "message": "How many days of leave do I get?"}
    silent = {"isDone": False, "message": " "}
    model_gateway["verdicts"] = [silent, said]
    assert _speak(company, question).json() == said, "silence is asked for again"
    model_gateway["verdicts"] = [silent, silent]
    assert _speak(company, question).status_code == 503


def _speak(company, question):
    return company.client.post(
        "/internal/next-message", json=question, headers=company.headers("builder")
    )
