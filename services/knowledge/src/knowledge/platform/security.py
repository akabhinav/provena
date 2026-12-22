"""Knows who is asking. It accepts the same two kinds of tokens as the Java services."""

import base64
import time
from collections.abc import Callable
from dataclasses import dataclass
from functools import lru_cache
from typing import Annotated
from uuid import UUID

import jwt
from cryptography.hazmat.primitives.asymmetric.ec import (
    EllipticCurvePrivateKey,
    EllipticCurvePublicKey,
)
from cryptography.hazmat.primitives.serialization import load_der_private_key, load_der_public_key
from fastapi import Depends, Header

from knowledge.platform.errors import KnownError, not_allowed
from knowledge.platform.settings import settings

INTERNAL_ISSUER = "provena-internal"
SERVICE_NAME = "knowledge"
LIFETIME_SECONDS = 120
# Only these services may call us.
CALLERS = ("studio-api", "agent-runtime")


@dataclass(frozen=True)
class Caller:
    """Who is asking, and for which company. It comes from a signed token, never from a body."""

    tenant_id: UUID
    user_id: str
    name: str
    roles: frozenset[str]
    is_internal: bool = False


def service_caller(tenant_id: UUID) -> Caller:
    """This service itself, acting for a company with no person behind it."""
    return Caller(tenant_id, f"service:{SERVICE_NAME}", SERVICE_NAME, frozenset())


def read_caller(authorization: Annotated[str | None, Header()] = None) -> Caller:
    """Checks the token of a request."""
    if not authorization or not authorization.startswith("Bearer "):
        raise KnownError(401, "sign_in", "Sign in first")
    token = authorization.removeprefix("Bearer ")
    try:
        # This first look is not trusted. It only decides which check the token must pass.
        issuer = jwt.decode(token, options={"verify_signature": False}).get("iss")
        is_internal = issuer == INTERNAL_ISSUER
        claims = _read_internal(token) if is_internal else _read_user(token)
    except jwt.PyJWTError as error:
        raise KnownError(401, "sign_in", "Your sign-in has ended. Sign in again") from error
    if "tenant_id" not in claims:
        raise not_allowed("Your account does not belong to a company yet")
    return Caller(
        UUID(claims["tenant_id"]),
        claims["sub"],
        claims.get("name", claims["sub"]),
        frozenset(claims.get("roles", [])),
        is_internal,
    )


def read_internal_caller(caller: Annotated[Caller, Depends(read_caller)]) -> Caller:
    """Only our own services may use the internal paths."""
    if not caller.is_internal:
        raise not_allowed("Only services can do this")
    return caller


def require_role(*allowed: str) -> Callable[[Caller], Caller]:
    """Makes a check that lets only some roles through."""

    def check(caller: Annotated[Caller, Depends(read_caller)]) -> Caller:
        if not caller.roles & set(allowed):
            raise not_allowed(
                f"You need the role {' or '.join(allowed)} for this. "
                "An admin of your company can give it to you."
            )
        return caller

    return check


def issue_token(audience: str, caller: Caller) -> str:
    """The token works for two minutes, and only at the named service."""
    now = int(time.time())
    claims = {
        "iss": INTERNAL_ISSUER,
        "aud": [audience],
        "sub": caller.user_id,
        "name": caller.name,
        "tenant_id": str(caller.tenant_id),
        "roles": sorted(caller.roles),
        "scope": "internal",
        "iat": now,
        "exp": now + LIFETIME_SECONDS,
    }
    return jwt.encode(claims, _own_key(), algorithm="ES256", headers={"kid": SERVICE_NAME})


def _read_internal(token: str) -> dict:
    """A caller may have two keys for a while, when its key is being changed."""
    keys = _caller_keys().get(jwt.get_unverified_header(token).get("kid"), [])
    for key in keys:
        try:
            return _read_signed_by(key, token)
        except jwt.InvalidSignatureError:
            continue
    raise jwt.InvalidTokenError("None of our callers made this token")


def _read_signed_by(key: EllipticCurvePublicKey, token: str) -> dict:
    claims = jwt.decode(
        token,
        key,
        algorithms=["ES256"],
        audience=SERVICE_NAME,
        issuer=INTERNAL_ISSUER,
        options={"require": ["exp", "sub", "aud"]},
    )
    if claims.get("scope") != "internal":
        raise jwt.InvalidTokenError("A sandbox has no way into this service")
    return claims


def _read_user(token: str) -> dict:
    key = _user_keys().get_signing_key_from_jwt(token)
    return jwt.decode(
        token,
        key.key,
        algorithms=["RS256"],
        audience=settings().auth_audience,
        issuer=settings().auth_issuer,
        options={"require": ["exp", "sub", "aud"]},
    )


@lru_cache
def _own_key() -> EllipticCurvePrivateKey:
    return load_der_private_key(base64.b64decode(settings().internal_private_key), None)


@lru_cache
def _caller_keys() -> dict[str, list[EllipticCurvePublicKey]]:
    """Other services stay out, because their keys are not even read."""
    keys: dict[str, list[EllipticCurvePublicKey]] = {}
    for entry in settings().internal_public_keys.split(","):
        name, _, key = entry.strip().partition("=")
        if name in CALLERS:
            keys.setdefault(name, []).append(load_der_public_key(base64.b64decode(key)))
    return keys


@lru_cache
def _user_keys() -> jwt.PyJWKClient:
    return jwt.PyJWKClient(settings().auth_jwks_uri)
