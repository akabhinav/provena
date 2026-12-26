"""Stores collections, their sources and their search tests."""

from uuid import UUID, uuid4

from knowledge.collection.models import (
    ChangeCollection,
    NewCollection,
    NewSearchTest,
)
from knowledge.platform.database import Connection

COLLECTION = """
    select c.collection_id, c.name, c.description, c.readers,
           (select count(*) from source s
            where s.tenant_id = c.tenant_id and s.collection_id = c.collection_id) as sources,
           (select count(*) from snapshot_part part
            join passage p using (tenant_id, version_id)
            where part.tenant_id = c.tenant_id and part.snapshot_id = c.live_snapshot) as passages,
           exists (select 1 from load_job j
                   where j.tenant_id = c.tenant_id
                     and j.collection_id = c.collection_id) as is_loading
    from collection c
    where c.tenant_id = %s
"""


def add(connection: Connection, tenant_id: UUID, new: NewCollection) -> UUID:
    """Saves a new, empty collection."""
    collection_id = uuid4()
    connection.execute(
        """
        insert into collection (tenant_id, collection_id, name, description, readers)
        values (%s, %s, %s, %s, %s)
        """,
        [tenant_id, collection_id, new.name, new.description, new.readers],
    )
    return collection_id


def find_all(connection: Connection, tenant_id: UUID) -> list[dict]:
    """All collections of a company."""
    return connection.execute(COLLECTION + " order by c.name", [tenant_id]).fetchall()


def find(connection: Connection, tenant_id: UUID, collection_id: UUID) -> dict | None:
    """One collection."""
    return connection.execute(
        COLLECTION + " and c.collection_id = %s", [tenant_id, collection_id]
    ).fetchone()


def change(
    connection: Connection, tenant_id: UUID, collection_id: UUID, new: ChangeCollection
) -> None:
    """Saves the description and the readers. The readers count from the next search on."""
    connection.execute(
        """
        update collection set description = %s, readers = %s
        where tenant_id = %s and collection_id = %s
        """,
        [new.description, new.readers, tenant_id, collection_id],
    )


def delete(connection: Connection, tenant_id: UUID, collection_id: UUID) -> None:
    """Removes a collection with everything in it."""
    for table in ("load_job", "load_plan", "collection"):
        connection.execute(
            f"delete from {table} where tenant_id = %s and collection_id = %s",  # noqa: S608
            [tenant_id, collection_id],
        )


def add_source(connection: Connection, tenant_id: UUID, source: dict) -> UUID:
    """Saves a document, or the address of a page."""
    source_id = uuid4()
    connection.execute(
        """
        insert into source (tenant_id, source_id, collection_id, kind, title, link, content)
        values (%s, %s, %s, %s, %s, %s, %s)
        """,
        [
            tenant_id,
            source_id,
            source["collection_id"],
            source["kind"],
            source["title"],
            source["link"],
            source["content"],
        ],
    )
    return source_id


def find_sources(connection: Connection, tenant_id: UUID, collection_id: UUID) -> list[dict]:
    """All sources of a collection, without their content."""
    return connection.execute(
        """
        select source_id, kind, title, link, readers, problem, loaded_at, website_id
        from source
        where tenant_id = %s and collection_id = %s
        order by title
        """,
        [tenant_id, collection_id],
    ).fetchall()


def find_source_content(connection: Connection, tenant_id: UUID, source_id: UUID) -> bytes | None:
    """The original file."""
    row = connection.execute(
        "select content from source where tenant_id = %s and source_id = %s",
        [tenant_id, source_id],
    ).fetchone()
    return row["content"] if row else None


def set_source_readers(
    connection: Connection, tenant_id: UUID, source_id: UUID, readers: list[str]
) -> bool:
    """Returns false if there is no such source."""
    result = connection.execute(
        "update source set readers = %s where tenant_id = %s and source_id = %s",
        [readers, tenant_id, source_id],
    )
    return result.rowcount == 1


def delete_source(connection: Connection, tenant_id: UUID, source_id: UUID) -> UUID | None:
    """Removes a source and all its passages. It returns the collection that it was in."""
    row = connection.execute(
        "delete from source where tenant_id = %s and source_id = %s returning collection_id",
        [tenant_id, source_id],
    ).fetchone()
    return row["collection_id"] if row else None


def find_snapshots(connection: Connection, tenant_id: UUID, collection_id: UUID) -> list[dict]:
    """The latest loads of a collection."""
    return connection.execute(
        """
        select s.snapshot_id, s.status, s.problems, s.created_at,
               s.snapshot_id is not distinct from c.live_snapshot as is_live
        from snapshot s
        join collection c using (tenant_id, collection_id)
        where s.tenant_id = %s and s.collection_id = %s
        order by s.created_at desc
        limit 20
        """,
        [tenant_id, collection_id],
    ).fetchall()


def add_test(
    connection: Connection, tenant_id: UUID, collection_id: UUID, new: NewSearchTest
) -> UUID:
    """Saves a search test."""
    test_id = uuid4()
    connection.execute(
        """
        insert into search_test (tenant_id, test_id, collection_id, question, source_id)
        values (%s, %s, %s, %s, %s)
        """,
        [tenant_id, test_id, collection_id, new.question, new.source_id],
    )
    return test_id


def find_tests(connection: Connection, tenant_id: UUID, collection_id: UUID) -> list[dict]:
    """All search tests of a collection."""
    return connection.execute(
        """
        select test_id, question, source_id from search_test
        where tenant_id = %s and collection_id = %s
        order by question
        """,
        [tenant_id, collection_id],
    ).fetchall()


def delete_test(connection: Connection, tenant_id: UUID, test_id: UUID) -> None:
    """Removes a search test."""
    connection.execute(
        "delete from search_test where tenant_id = %s and test_id = %s", [tenant_id, test_id]
    )
