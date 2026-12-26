"""A company uses its own key for a model provider."""

from uuid import uuid4

import pytest
from people import MODEL_SIMULATOR, MODELS, STUDIO, http

KEYS = f"{MODELS}/v1/own-keys"
PRACTICE = f"{KEYS}/second"
QUESTION = {"wish": "Water the plants, see the helpful documents"}


@pytest.fixture
def own_key(lena):
    key = f"made-up-{uuid4().hex}"
    yield key
    lena.ask("DELETE", PRACTICE)


def offer(offers: list[dict]) -> dict:
    return next(offer for offer in offers if offer["provider"] == "second")


def times_used(key: str) -> int:
    return http.get(f"{MODEL_SIMULATOR}/keys").json().get(key, 0)


def test_new_work_is_paid_with_the_own_key_until_it_is_removed(lena, own_key):
    saved = offer(lena.put(PRACTICE, {"key": own_key}))
    assert saved["ending"] == own_key[-4:]
    assert own_key not in str(saved)

    after_trial = times_used(own_key)
    assert after_trial == 1
    lena.post(f"{STUDIO}/v1/agent-plans", QUESTION)
    after_plan = times_used(own_key)
    assert after_plan > after_trial

    assert lena.ask("DELETE", PRACTICE).status_code == 200
    lena.post(f"{STUDIO}/v1/agent-plans", QUESTION)
    assert times_used(own_key) == after_plan


def test_the_key_of_one_company_never_pays_for_another(lena, asha, own_key):
    lena.put(PRACTICE, {"key": own_key})
    before = times_used(own_key)
    asha.post(f"{STUDIO}/v1/agent-plans", QUESTION)
    assert times_used(own_key) == before


def test_a_key_that_the_provider_refuses_is_not_saved(lena):
    refused = lena.ask("PUT", PRACTICE, {"key": "unknown-to-everybody"})
    assert refused.status_code == 400
    assert "does not accept the key" in refused.json()["message"]
    assert "unknown-to-everybody" not in refused.text
    assert offer(lena.get(KEYS))["ending"] is None


def test_only_admins_see_and_change_keys(asha, lena):
    assert asha.ask("GET", KEYS).status_code == 403
    assert asha.ask("PUT", PRACTICE, {"key": "made-up-key-of-asha"}).status_code == 403
    assert lena.ask("PUT", f"{KEYS}/embedding", {"key": "made-up-key-of-lena"}).status_code == 404
    titles = {offer["title"] for offer in lena.get(KEYS)}
    assert {"Anthropic", "OpenAI", "Google Gemini", "Sarvam AI"} <= titles
