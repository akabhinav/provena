"""Stores loaded text and snapshots."""

from uuid import UUID, uuid4

from pgvector import Vector

from knowledge.loading.rules import CutPassage
from knowledge.platform.database import Connection


def find_sources(connection: Connection, tenant_id: UUID, collection_id: UUID) -> list[dict]:
    """All sources of a collection. The files are read later, one at a time."""
    return connection.execute(
        """
        select source_id, kind, title, link from source
        where tenant_id = %s and collection_id = %s
        order by source_id
        """,
        [tenant_id, collection_id],
    ).fetchall()


def find_version(
    connection: Connection, tenant_id: UUID, source_id: UUID, content_hash: str
) -> dict | None:
    """The newest load of the same text, if there is one."""
    return connection.execute(
        """
        select version_id, model from source_version
        where tenant_id = %s and source_id = %s and content_hash = %s
        limit 1
        """,
        [tenant_id, source_id, content_hash],
    ).fetchone()


def save_version(
    connection: Connection,
    tenant_id: UUID,
    version: dict,
    passages: list[tuple[CutPassage, list[float]]],
) -> UUID:
    """Saves the passages of one source."""
    version_id = uuid4()
    connection.execute(
        """
        insert into source_version (tenant_id, version_id, source_id, content_hash, model)
        values (%s, %s, %s, %s, %s)
        """,
        [tenant_id, version_id, version["source_id"], version["hash"], version["model"]],
    )
    with connection.cursor() as cursor:
        cursor.executemany(
            """
            insert into passage (tenant_id, version_id, position, heading, body, embedding)
            values (%s, %s, %s, %s, %s, %s)
            """,
            [
                (tenant_id, version_id, position, cut.heading, cut.body, Vector(vector))
                for position, (cut, vector) in enumerate(passages, start=1)
            ],
        )
    return version_id


def set_source_result(
    connection: Connection, tenant_id: UUID, source_id: UUID, problem: str | None
) -> None:
    """Shows people how the last load of a source went."""
    connection.execute(
        """
        update source set problem = %s, loaded_at = now()
        where tenant_id = %s and source_id = %s
        """,
        [problem, tenant_id, source_id],
    )


def find_live_version(connection: Connection, tenant_id: UUID, source_id: UUID) -> dict | None:
    """What the live snapshot has of this source. It stays if a page is down for a day."""
    return connection.execute(
        """
        select v.version_id, v.model
        from source s
        join collection c using (tenant_id, collection_id)
        join snapshot_part part on part.tenant_id = c.tenant_id
          and part.snapshot_id = c.live_snapshot
        join source_version v on v.tenant_id = part.tenant_id and v.version_id = part.version_id
          and v.source_id = s.source_id
        where s.tenant_id = %s and s.source_id = %s
        """,
        [tenant_id, source_id],
    ).fetchone()


def add_snapshot(
    connection: Connection, tenant_id: UUID, snapshot: dict, version_ids: list[UUID]
) -> UUID:
    """Saves a snapshot. It is not live yet."""
    snapshot_id = uuid4()
    connection.execute(
        """
        insert into snapshot (tenant_id, snapshot_id, collection_id, model, status)
        values (%s, %s, %s, %s, 'REFUSED')
        """,
        [tenant_id, snapshot_id, snapshot["collection_id"], snapshot["model"]],
    )
    # A source that a person deleted during the load is gone, so its version is left out.
    connection.execute(
        """
        insert into snapshot_part (tenant_id, snapshot_id, version_id)
        select tenant_id, %s, version_id from source_version
        where tenant_id = %s and version_id = any(%s)
        """,
        [snapshot_id, tenant_id, version_ids],
    )
    return snapshot_id


def refuse(connection: Connection, tenant_id: UUID, snapshot_id: UUID, problems: list[str]) -> None:
    """Keeps the reasons, so that a person can see them."""
    connection.execute(
        "update snapshot set problems = %s where tenant_id = %s and snapshot_id = %s",
        [problems, tenant_id, snapshot_id],
    )


def put_live(
    connection: Connection, tenant_id: UUID, collection_id: UUID, snapshot_id: UUID
) -> None:
    """Moves one pointer. Every search sees the old picture or the new one, never a mix."""
    connection.execute(
        "update snapshot set status = 'READY' where tenant_id = %s and snapshot_id = %s",
        [tenant_id, snapshot_id],
    )
    connection.execute(
        "update collection set live_snapshot = %s where tenant_id = %s and collection_id = %s",
        [snapshot_id, tenant_id, collection_id],
    )


def remove_old(connection: Connection, tenant_id: UUID, collection_id: UUID) -> None:
    """Keeps the last ten snapshots, and only the text that one of them uses."""
    connection.execute(
        """
        delete from snapshot
        where tenant_id = %(tenant)s and collection_id = %(collection)s
          and snapshot_id not in (
            select snapshot_id from snapshot
            where tenant_id = %(tenant)s and collection_id = %(collection)s
            order by created_at desc limit 10)
          and snapshot_id is distinct from (
            select live_snapshot from collection
            where tenant_id = %(tenant)s and collection_id = %(collection)s)
        """,
        {"tenant": tenant_id, "collection": collection_id},
    )
    connection.execute(
        """
        delete from source_version v
        using source s
        where s.tenant_id = v.tenant_id and s.source_id = v.source_id
          and v.tenant_id = %s and s.collection_id = %s
          and not exists (select 1 from snapshot_part part
                          where part.tenant_id = v.tenant_id and part.version_id = v.version_id)
        """,
        [tenant_id, collection_id],
    )
