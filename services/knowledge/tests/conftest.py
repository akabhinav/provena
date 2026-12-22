"""Starts a real PostgreSQL and replaces only the model gateway."""

import base64
import hashlib
import math
import os
import re
import time
from uuid import uuid4

import jwt
import psycopg
import pytest
from cryptography.hazmat.primitives import serialization as form
from cryptography.hazmat.primitives.asymmetric import ec
from fastapi.testclient import TestClient
from testcontainers.postgres import PostgresContainer

KEYS = {
    name: ec.generate_private_key(ec.SECP256R1())
    for name in ("agent-runtime", "tool-gateway", "knowledge")
}
SETUP = """
create role provena_owner login password 'provena_owner';
create role provena_app login password 'provena_app';
grant create on database provena to provena_owner;
create extension if not exists vector;
"""


def private_text(name: str) -> str:
    key = KEYS[name].private_bytes(form.Encoding.DER, form.PrivateFormat.PKCS8, form.NoEncryption())
    return base64.b64encode(key).decode()


def public_text(name: str) -> str:
    key = KEYS[name].public_key()
    return base64.b64encode(
        key.public_bytes(form.Encoding.DER, form.PublicFormat.SubjectPublicKeyInfo)
    ).decode()


def fake_vector(text: str) -> list[float]:
    """Texts that share words get vectors that point the same way."""
    vector = [0.0] * 512
    for word in re.findall(r"[a-z0-9]{3,}", text.lower()):
        vector[int(hashlib.sha256(word.encode()).hexdigest(), 16) % 512] += 1
    length = math.sqrt(sum(value * value for value in vector)) or 1
    return [value / length for value in vector] if any(vector) else [1.0, *vector[1:]]


@pytest.fixture(scope="session")
def client():
    with PostgresContainer(
        "pgvector/pgvector:1.0.0-pg18-trixie", dbname="provena", driver=None
    ) as database:
        with psycopg.connect(database.get_connection_url()) as connection:
            connection.execute(SETUP)
        os.environ.update(
            DB_HOST=database.get_container_host_ip(),
            DB_PORT=str(database.get_exposed_port(5432)),
            INTERNAL_PRIVATE_KEY=private_text("knowledge"),
            INTERNAL_PUBLIC_KEYS=",".join(f"{name}={public_text(name)}" for name in KEYS),
            WORKER_ENABLED="false",
        )
        from knowledge.app import create_app

        with TestClient(create_app(), raise_server_exceptions=False) as test_client:
            yield test_client


@pytest.fixture(autouse=True)
def model_gateway(monkeypatch):
    """Answers like the gateway would. A test can change the verdict."""
    from knowledge.platform import model_gateway as gateway

    state = {"model": "words-1", "verdicts": [], "embedded": 0}

    def post(_caller, path, body):
        if path == "/internal/embeddings":
            state["embedded"] += len(body["texts"])
            return {
                "model": state["model"],
                "vectors": [fake_vector(text) for text in body["texts"]],
            }
        verdict = state["verdicts"].pop(0)
        return {"toolRequests": [{"id": "1", "arguments": verdict}] if verdict else []}

    monkeypatch.setattr(gateway, "_post", post)
    return state


class Company:
    """A company with people who send requests."""

    def __init__(self, client: TestClient) -> None:
        self.client = client
        self.tenant_id = str(uuid4())

    def headers(self, *roles: str, sender="agent-runtime", signer=None, **changes) -> dict:
        """The sender is the name in the token. The signer is the service whose key made it."""
        now = int(time.time())
        claims = {
            "iss": "provena-internal",
            "aud": ["knowledge"],
            "sub": "asha",
            "tenant_id": self.tenant_id,
            "roles": list(roles),
            "scope": "internal",
            "exp": now + 60,
        } | changes
        key = KEYS[signer or sender]
        token = jwt.encode(claims, key, algorithm="ES256", headers={"kid": sender})
        return {"Authorization": f"Bearer {token}"}

    def create(self, name: str, readers: list[str] | None = None) -> str:
        body = {"name": name, "readers": readers or []}
        answer = self.client.post("/v1/collections", json=body, headers=self.headers("builder"))
        assert answer.status_code == 201, answer.text
        return answer.json()["collection"]["collectionId"]

    def upload(self, collection_id: str, name: str, text: str | bytes) -> dict:
        answer = self.client.post(
            f"/v1/collections/{collection_id}/files",
            files={"file": (name, text)},
            headers=self.headers("builder"),
        )
        assert answer.status_code == 201, answer.text
        return answer.json()

    def read(self, collection_id: str) -> dict:
        address = f"/v1/collections/{collection_id}"
        return self.client.get(address, headers=self.headers("builder")).json()

    def search(self, query: str, collections: list[str], *roles: str) -> list[dict]:
        answer = self.client.post(
            "/internal/search",
            json={"collections": collections, "query": query, "limit": 5},
            headers=self.headers(*roles),
        )
        assert answer.status_code == 200, answer.text
        return answer.json()["passages"]


@pytest.fixture
def company(client):
    return Company(client)


@pytest.fixture
def other_company(client):
    return Company(client)


@pytest.fixture
def load():
    """Does all waiting loads now."""
    from knowledge.loading.worker import work_once

    def run():
        while work_once():
            pass

    return run
