"""Puts the service together. Start here to read the code."""

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI, Response
from opentelemetry import trace
from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
from opentelemetry.instrumentation.fastapi import FastAPIInstrumentor
from opentelemetry.sdk.resources import Resource
from opentelemetry.sdk.trace import TracerProvider
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from prometheus_client import generate_latest

from knowledge.collection import controller as collection
from knowledge.judging import controller as judging
from knowledge.loading.worker import LoadWorker
from knowledge.platform import audit
from knowledge.platform.body_limit import BodyLimit
from knowledge.platform.database import migrate, queue_transaction
from knowledge.platform.errors import add_error_handlers
from knowledge.platform.settings import settings
from knowledge.search import controller as search
from knowledge.website import controller as website


@asynccontextmanager
async def _life(_: FastAPI) -> AsyncIterator[None]:
    migrate()
    # One large website must not keep all others waiting.
    workers = [LoadWorker() for _ in range(settings().load_workers)]
    for worker in workers:
        worker.start()
    yield
    for worker in workers:
        worker.ask_to_stop()
    for worker in workers:
        worker.wait_for_end()


def create_app() -> FastAPI:
    """Builds the web application."""
    app = FastAPI(title="Provena knowledge service", lifespan=_life, openapi_url="/openapi")
    add_error_handlers(app)
    app.add_middleware(BodyLimit)
    for part in (collection, website, search, judging, audit):
        app.include_router(part.router)
    app.add_api_route("/health", _health, include_in_schema=False)
    app.add_api_route("/metrics", _metrics, include_in_schema=False)
    if settings().tracing_enabled:
        _send_traces(app)
    return app


def _health() -> dict:
    with queue_transaction() as connection:
        connection.execute("select 1")
    return {"status": "UP"}


def _metrics() -> Response:
    return Response(generate_latest(), media_type="text/plain; version=0.0.4")


def _send_traces(app: FastAPI) -> None:
    provider = TracerProvider(resource=Resource.create({"service.name": "knowledge"}))
    provider.add_span_processor(BatchSpanProcessor(OTLPSpanExporter(settings().otlp_traces_url)))
    trace.set_tracer_provider(provider)
    FastAPIInstrumentor.instrument_app(app, excluded_urls="health,metrics")
