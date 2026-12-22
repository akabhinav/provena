"""Calls the model gateway. No other part of this service talks to a model."""

from functools import lru_cache

import httpx
from opentelemetry.propagate import inject

from knowledge.platform.errors import KnownError
from knowledge.platform.security import Caller, issue_token
from knowledge.platform.settings import settings

LARGEST_BATCH = 64
TIMEOUT_SECONDS = 90


def embed(caller: Caller, texts: list[str]) -> tuple[str, list[list[float]]]:
    """Turns texts into vectors. It also returns the name of the model that made them."""
    model = ""
    vectors: list[list[float]] = []
    for start in range(0, len(texts), LARGEST_BATCH):
        batch = {"texts": texts[start : start + LARGEST_BATCH]}
        answer = _post(caller, "/internal/embeddings", batch)
        model = answer["model"]
        vectors.extend(answer["vectors"])
    return model, vectors


def ask_with_tool(caller: Caller, system: str, question: str, tool: dict) -> dict | None:
    """Asks a model for an answer in the shape of a tool. None means that it did not use it."""
    request = {
        "payer": {},
        "purpose": "studio",
        "tier": "balanced",
        "fallbackTier": "fast",
        "messages": [{"role": "system", "text": system}, {"role": "user", "text": question}],
        "tools": [tool],
        "maxOutputTokens": 2000,
        "currency": "USD",
        "rehearsal": 0,
    }
    requests = _post(caller, "/internal/completions", request)["toolRequests"]
    return requests[0]["arguments"] if requests else None


def _post(caller: Caller, path: str, body: dict) -> dict:
    headers = {"Authorization": f"Bearer {issue_token('model-gateway', caller)}"}
    inject(headers)
    try:
        response = _client().post(path, json=body, headers=headers)
    except httpx.HTTPError as error:
        raise KnownError(503, "try_again_later", "The model gateway does not answer") from error
    if response.is_error:
        message = response.json().get("message", "The model gateway refused this")
        raise KnownError(response.status_code, "model_gateway", message)
    return response.json()


@lru_cache
def _client() -> httpx.Client:
    # Our own services are called directly, never through a proxy.
    return httpx.Client(
        base_url=settings().model_gateway_url, timeout=TIMEOUT_SECONDS, trust_env=False
    )
