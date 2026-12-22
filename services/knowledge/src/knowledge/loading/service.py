"""Loads a collection from beginning to end and puts it live if its search tests pass."""

import hashlib
from uuid import UUID

from knowledge.collection import repository as collections
from knowledge.loading import repository
from knowledge.loading.parsing import UnreadableFileError, parse
from knowledge.loading.queue import LoadJob
from knowledge.loading.rules import cut, kind_of_file
from knowledge.loading.web import PageError, load_page
from knowledge.platform.database import tenant_transaction
from knowledge.platform.model_gateway import embed
from knowledge.platform.security import service_caller
from knowledge.search import repository as searches

TEST_DEPTH = 5


def load(job: LoadJob) -> None:
    """One full load. It can run again at any moment without harm."""
    tenant_id, collection_id = job.tenant_id, job.collection_id
    # A question for the model tells us which model is in use now.
    model, _ = embed(service_caller(tenant_id), ["ready"])
    with tenant_transaction(tenant_id) as connection:
        sources = repository.find_sources(connection, tenant_id, collection_id)
    loaded = [_load_source(tenant_id, source, model) for source in sources]
    versions = [version for version in loaded if version is not None]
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


def _load_source(tenant_id: UUID, source: dict, model: str) -> UUID | None:
    """One bad document must not stop the others, so its problem is written next to it."""
    source_id = source["source_id"]
    try:
        content = _read_content(tenant_id, source)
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
        return load_page(source["link"])
    with tenant_transaction(tenant_id) as connection:
        content = collections.find_source_content(connection, tenant_id, source["source_id"])
    if content is None:
        raise UnreadableFileError("The file is gone")
    return content


def _save(tenant_id: UUID, source: dict, content: bytes, model: str) -> UUID:
    content_hash = hashlib.sha256(content).hexdigest()
    with tenant_transaction(tenant_id) as connection:
        known = repository.find_version(connection, tenant_id, source["source_id"], content_hash)
    if known and known["model"] == model:
        return known["version_id"]
    kind = "html" if source["kind"] == "PAGE" else kind_of_file(source["title"])
    passages = cut(parse(kind, content))
    _, vectors = embed(service_caller(tenant_id), [passage.text_to_embed() for passage in passages])
    version = {"source_id": source["source_id"], "hash": content_hash, "model": model}
    with tenant_transaction(tenant_id) as connection:
        return repository.save_version(
            connection, tenant_id, version, list(zip(passages, vectors, strict=True))
        )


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
