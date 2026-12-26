"""Keeps collections and their sources."""

from uuid import UUID

from psycopg.errors import UniqueViolation

from knowledge.collection import repository
from knowledge.collection.models import (
    ChangeCollection,
    Collection,
    CollectionView,
    NewCollection,
    NewSearchTest,
    SearchTest,
    Snapshot,
    Source,
)
from knowledge.loading import queue
from knowledge.loading.rules import kind_of_file
from knowledge.platform.audit import add_audit
from knowledge.platform.database import tenant_transaction
from knowledge.platform.errors import KnownError, invalid, not_found
from knowledge.platform.security import Caller
from knowledge.website import repository as websites
from knowledge.website.models import LoadPlan, Website

LARGEST_FILE = 25 * 1024 * 1024


def list_collections(caller: Caller) -> list[Collection]:
    """All collections of the company. The list shows no content."""
    with tenant_transaction(caller.tenant_id) as connection:
        rows = repository.find_all(connection, caller.tenant_id)
    return [Collection(**row) for row in rows]


def read(caller: Caller, collection_id: UUID) -> CollectionView:
    """One collection with its sources, loads and tests."""
    tenant_id = caller.tenant_id
    with tenant_transaction(tenant_id) as connection:
        found = repository.find(connection, tenant_id, collection_id)
        if found is None:
            raise not_found("The collection")
        sources = repository.find_sources(connection, tenant_id, collection_id)
        snapshots = repository.find_snapshots(connection, tenant_id, collection_id)
        tests = repository.find_tests(connection, tenant_id, collection_id)
        sites = websites.find_all(connection, tenant_id, collection_id)
        plan = websites.find_plan(connection, tenant_id, collection_id)
    return CollectionView(
        collection=Collection(**found),
        sources=[Source(**row) for row in sources],
        snapshots=[Snapshot(**row) for row in snapshots],
        tests=[SearchTest(**row) for row in tests],
        websites=[Website(**row) for row in sites],
        plan=LoadPlan(**plan) if plan else None,
    )


def create(caller: Caller, new: NewCollection) -> CollectionView:
    """Starts an empty collection."""
    try:
        with tenant_transaction(caller.tenant_id) as connection:
            collection_id = repository.add(connection, caller.tenant_id, new)
            add_audit(connection, caller, "collection.create", str(collection_id))
    except UniqueViolation as error:
        raise KnownError(409, "name_taken", "Another collection has this name") from error
    return read(caller, collection_id)


def change(caller: Caller, collection_id: UUID, new: ChangeCollection) -> CollectionView:
    """Changes who may read a collection. The next search already follows it."""
    with tenant_transaction(caller.tenant_id) as connection:
        repository.change(connection, caller.tenant_id, collection_id, new)
        add_audit(connection, caller, "collection.change", str(collection_id))
    return read(caller, collection_id)


def delete(caller: Caller, collection_id: UUID) -> None:
    """Removes a collection for good."""
    with tenant_transaction(caller.tenant_id) as connection:
        repository.delete(connection, caller.tenant_id, collection_id)
        add_audit(connection, caller, "collection.delete", str(collection_id))


def add_file(caller: Caller, collection_id: UUID, name: str, content: bytes) -> CollectionView:
    """Keeps the file and asks a worker to load it."""
    if len(content) > LARGEST_FILE:
        raise invalid("A file may have at most 25 MB")
    kind_of_file(name)
    source = {"kind": "FILE", "title": name[:200], "link": "", "content": content}
    return _add_source(caller, collection_id, source)


def add_page(caller: Caller, collection_id: UUID, address: str) -> CollectionView:
    """Keeps the address of a page and asks a worker to load it."""
    source = {"kind": "PAGE", "title": address[:200], "link": address, "content": None}
    return _add_source(caller, collection_id, source)


def read_file(caller: Caller, source_id: UUID) -> bytes:
    """Gives an original file back to the people who manage the collection."""
    with tenant_transaction(caller.tenant_id) as connection:
        content = repository.find_source_content(connection, caller.tenant_id, source_id)
    if content is None:
        raise not_found("The file")
    return content


def change_readers(caller: Caller, source_id: UUID, readers: list[str]) -> None:
    """Changes who may read one source. The next search already follows it."""
    with tenant_transaction(caller.tenant_id) as connection:
        if not repository.set_source_readers(connection, caller.tenant_id, source_id, readers):
            raise not_found("The source")
        add_audit(connection, caller, "source.readers", str(source_id))


def delete_source(caller: Caller, source_id: UUID) -> None:
    """Removes a source. Its passages are gone from the live snapshot at once."""
    with tenant_transaction(caller.tenant_id) as connection:
        if repository.delete_source(connection, caller.tenant_id, source_id) is None:
            raise not_found("The source")
        add_audit(connection, caller, "source.delete", str(source_id))


def add_test(caller: Caller, collection_id: UUID, new: NewSearchTest) -> CollectionView:
    """Adds a question that every later load must answer."""
    if new.source_id not in {source.source_id for source in read(caller, collection_id).sources}:
        raise not_found("The source")
    with tenant_transaction(caller.tenant_id) as connection:
        repository.add_test(connection, caller.tenant_id, collection_id, new)
    return read(caller, collection_id)


def delete_test(caller: Caller, test_id: UUID) -> None:
    """Removes a search test."""
    with tenant_transaction(caller.tenant_id) as connection:
        repository.delete_test(connection, caller.tenant_id, test_id)


def load_again(caller: Caller, collection_id: UUID) -> CollectionView:
    """Loads all pages and files of a collection again."""
    read(caller, collection_id)
    with tenant_transaction(caller.tenant_id) as connection:
        queue.add(connection, caller.tenant_id, collection_id)
    return read(caller, collection_id)


def _add_source(caller: Caller, collection_id: UUID, source: dict) -> CollectionView:
    read(caller, collection_id)
    with tenant_transaction(caller.tenant_id) as connection:
        source_id = repository.add_source(
            connection, caller.tenant_id, {**source, "collection_id": collection_id}
        )
        queue.add(connection, caller.tenant_id, collection_id)
        add_audit(connection, caller, "source.add", str(source_id))
    return read(caller, collection_id)
