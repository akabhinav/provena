"""Errors that a person can do something about."""

import logging

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from opentelemetry import trace

log = logging.getLogger(__name__)


class KnownError(Exception):
    """An error with a clear message for the person who asked."""

    def __init__(self, status: int, code: str, message: str) -> None:
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message


def not_found(what: str) -> KnownError:
    """The same answer for "does not exist" and "belongs to somebody else"."""
    return KnownError(404, "not_found", f"{what} was not found")


def not_allowed(message: str) -> KnownError:
    """The caller is known, but may not do this."""
    return KnownError(403, "not_allowed", message)


def invalid(message: str) -> KnownError:
    """The request itself is wrong."""
    return KnownError(400, "invalid_request", message)


def add_error_handlers(app: FastAPI) -> None:
    """Gives every error the same shape as in the other services."""

    @app.exception_handler(KnownError)
    def known(_: Request, error: KnownError) -> JSONResponse:
        return _answer(error.status, error.code, error.message)

    @app.exception_handler(RequestValidationError)
    def wrong_shape(_: Request, error: RequestValidationError) -> JSONResponse:
        first = error.errors()[0]
        field = ".".join(str(part) for part in first["loc"][1:])
        return _answer(400, "invalid_request", f"{field}: {first['msg']}")

    @app.exception_handler(Exception)
    def unknown(_: Request, error: Exception) -> JSONResponse:
        log.error("A request failed", exc_info=error)
        return _answer(500, "unexpected", "Something went wrong on our side")


def _answer(status: int, code: str, message: str) -> JSONResponse:
    trace_id = format(trace.get_current_span().get_span_context().trace_id, "032x")
    return JSONResponse({"code": code, "message": message, "traceId": trace_id}, status)
