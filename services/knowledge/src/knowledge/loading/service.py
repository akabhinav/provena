"""Loads a collection from beginning to end and puts it live if its search tests pass."""

import hashlib
import time
from uuid import UUID

from knowledge.collection import repository as collections
from knowledge.loading import queue, repository
from knowledge.loading.parsing import UnreadableFileError, parse
from knowledge.loading.queue import LoadJob
from knowledge.loading.rules import cut, kind_of_file
from knowledge.loading.web import PageError, fetch
from knowledge.platform.database import queue_transaction, tenant_transaction
from knowledge.platform.model_gateway import embed
from knowledge.platform.security import service_caller
from knowledge.search import repository as searches
from knowledge.website.crawler import PageStore
from knowledge.website.service import walk_all

TEST_DEPTH = 5
HOLD_EVERY_SECONDS = 60


def load(job: LoadJob) -> None:
    """One full load. It can run again at any moment without harm."""
    tenant_id, collection_id = job.tenant_id, job.collection_id
    # A question for the model tells us which model is in use now.
    model, _ = embed(service_caller(tenant_id), ["ready"])
    versions = _load_sources(job, model)
    with tenant_transaction(tenant_id) as connection:
        if collections.find(connection, tenant_id, collection_id) is None:
            return
        snapshot = {"collection_id": collection_id, "model": model}
        snapshot_id = repository.add_snapshot(connection, tenant_id, snapshot, versions)
    problems = _failed_tests(tenant_id, collection_id, snapshot_id)
    with tenant_transaction(tenant_id) as connection:
        if problems:
            repository.refuse(connection, tenant_id, snapshot_id, problems)
        else:
            repository.put_live(connection, tenant_id, collection_id, snapshot_id)
            repository.remove_old(connection, tenant_id, collection_id)


def _load_sources(job: LoadJob, model: str) -> list[UUID]:
    """Websites come first, because they decide which pages there are."""
    tenant_id = job.tenant_id
    lease = _Lease(job)
    with PageStore() as store:
        walk_all(tenant_id, job.collection_id, store, lease.hold)
        with tenant_transaction(tenant_id) as connection:
            sources = repository.find_sources(connection, tenant_id, job.collection_id)
        versions = []
        for source in sources:
            lease.hold()
            versions.append(_load_source(tenant_id, source, model, store))
    return [version for version in versions if version is not None]


class _Lease:
    """A large website takes longer than a job may take, so the job is held from time to time."""

    def __init__(self, job: LoadJob) -> None:
        self._job = job
        self._held_at = time.monotonic()

    def hold(self) -> None:
        """Cheap to call after every page."""
        if time.monotonic() - self._held_at > HOLD_EVERY_SECONDS:
            with queue_transaction() as connection:
                queue.hold(connection, self._job)
            self._held_at = time.monotonic()


def _load_source(tenant_id: UUID, source: dict, model: str, store: PageStore) -> UUID | None:
    """One bad document must not stop the others, so its problem is written next to it."""
    source_id = source["source_id"]
    try:
        content = store.find(source["link"]) or _read_content(tenant_id, source)
        version_id = _save(tenant_id, source, content, model)
        problem = None
    except (PageError, UnreadableFileError) as error:
        problem = str(error)
        version_id = _keep_live_version(tenant_id, source_id, model)
    with tenant_transaction(tenant_id) as connection:
        repository.set_source_result(connection, tenant_id, source_id, problem)
    return version_id


def _read_content(tenant_id: UUID, source: dict) -> bytes:
    if source["kind"] == "PAGE":
        return fetch(source["link"]).content
    with tenant_transaction(tenant_id) as connection:
        content = collections.find_source_content(connection, tenant_id, source["source_id"])
    if content is None:
        raise UnreadableFileError("The file is gone")
    return content


def _save(tenant_id: UUID, source: dict, content: bytes, model: str) -> UUID:
    passages = cut(parse(_kind_of(source, content), content))
    # Many pages differ in every answer, but not in what a person reads. So the text counts.
    text = "\n".join(passage.text_to_embed() for passage in passages)
    content_hash = hashlib.sha256(text.encode()).hexdigest()
    with tenant_transaction(tenant_id) as connection:
        known = repository.find_version(connection, tenant_id, source["source_id"], content_hash)
    if known and known["model"] == model:
        return known["version_id"]
    _, vectors = embed(service_caller(tenant_id), [passage.text_to_embed() for passage in passages])
    version = {"source_id": source["source_id"], "hash": content_hash, "model": model}
    with tenant_transaction(tenant_id) as connection:
        return repository.save_version(
            connection, tenant_id, version, list(zip(passages, vectors, strict=True))
        )


def _kind_of(source: dict, content: bytes) -> str:
    if source["kind"] == "FILE":
        return kind_of_file(source["title"])
    return "pdf" if content.startswith(b"%PDF-") else "html"


def _keep_live_version(tenant_id: UUID, source_id: UUID, model: str) -> UUID | None:
    with tenant_transaction(tenant_id) as connection:
        live = repository.find_live_version(connection, tenant_id, source_id)
    # Vectors of two models cannot be compared, so old ones may not enter a new snapshot.
    return live["version_id"] if live and live["model"] == model else None


def _failed_tests(tenant_id: UUID, collection_id: UUID, snapshot_id: UUID) -> list[str]:
    with tenant_transaction(tenant_id) as connection:
        tests = collections.find_tests(connection, tenant_id, collection_id)
    if not tests:
        return []
    _, vectors = embed(service_caller(tenant_id), [test["question"] for test in tests])
    problems = []
    for test, vector in zip(tests, vectors, strict=True):
        with tenant_transaction(tenant_id) as connection:
            found = searches.find_sources_in_snapshot(
                connection,
                tenant_id,
                snapshot_id,
                searches.Question(test["question"], vector, TEST_DEPTH),
            )
        if test["source_id"] not in found:
            problems.append(f'"{test["question"]}" did not find its document')
    return problems
