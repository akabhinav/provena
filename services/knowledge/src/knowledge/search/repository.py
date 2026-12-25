"""Searches by meaning and by words at once."""

from dataclasses import dataclass
from uuid import UUID

from pgvector import Vector

from knowledge.platform.database import Connection
from knowledge.platform.security import Caller

# Each list gives a passage 1 / (60 + place). A passage high on both lists wins. (Reciprocal rank
# fusion; 60 is the usual value and keeps a single first place from deciding everything.)
HYBRID = """
    with near as (
      select p.version_id, p.position, 1 - (p.embedding <=> %(vector)s) as likeness,
             row_number() over (order by p.embedding <=> %(vector)s) as place
      from passage p
      where p.tenant_id = %(tenant)s and p.version_id = any(%(versions)s)
      order by p.embedding <=> %(vector)s
      limit 40
    ),
    query as (
      select replace(plainto_tsquery('english', %(text)s)::text, '&', '|')::tsquery as any_word,
             plainto_tsquery('english', %(text)s) as all_words
    ),
    worded as (
      select p.version_id, p.position, p.words @@ query.all_words as has_all,
             row_number() over (order by ts_rank_cd(p.words, query.any_word) desc) as place
      from passage p, query
      where p.tenant_id = %(tenant)s and p.version_id = any(%(versions)s)
        and p.words @@ query.any_word
      order by ts_rank_cd(p.words, query.any_word) desc
      limit 40
    )
    select version_id, position, v.source_id, p.heading, p.body,
           coalesce(near.likeness, 1 - (p.embedding <=> %(vector)s)) as likeness,
           coalesce(worded.has_all, false) as has_all
    from near
    full join worded using (version_id, position)
    join passage p using (version_id, position)
    join source_version v using (version_id)
    where p.tenant_id = %(tenant)s and v.tenant_id = %(tenant)s
    order by coalesce(1.0 / (60 + near.place), 0) + coalesce(1.0 / (60 + worded.place), 0) desc
    limit %(limit)s
"""


@dataclass(frozen=True)
class Question:
    """What to look for: the words, their vector, and how many passages to return."""

    text: str
    vector: list[float]
    limit: int


def find_readable_versions(
    connection: Connection, caller: Caller, collection_names: list[str]
) -> dict[UUID, dict]:
    """The rights are read fresh for each search, so a right that was taken away is gone at once."""
    rows = connection.execute(
        """
        select v.version_id, v.model, s.title, s.link
        from collection c
        join snapshot_part part on part.tenant_id = c.tenant_id
          and part.snapshot_id = c.live_snapshot
        join source_version v on v.tenant_id = part.tenant_id and v.version_id = part.version_id
        join source s on s.tenant_id = v.tenant_id and s.source_id = v.source_id
        where c.tenant_id = %(tenant)s and c.name = any(%(names)s)
          and (cardinality(c.readers) = 0 or c.readers && %(roles)s)
          and (cardinality(s.readers) = 0 or s.readers && %(roles)s)
        """,
        {"tenant": caller.tenant_id, "names": collection_names, "roles": list(caller.roles)},
    ).fetchall()
    return {row["version_id"]: row for row in rows}


def find_passages(
    connection: Connection, tenant_id: UUID, version_ids: list[UUID], question: Question
) -> list[dict]:
    """The best passages of these versions, best first."""
    # The index looks further until it has enough rows that pass the filter.
    connection.execute("set local hnsw.iterative_scan = strict_order")
    return connection.execute(
        HYBRID,
        {
            "tenant": tenant_id,
            "versions": version_ids,
            "vector": Vector(question.vector),
            "text": question.text,
            "limit": question.limit,
        },
    ).fetchall()


def pick_passages(
    connection: Connection, tenant_id: UUID, version_ids: list[UUID], count: int
) -> list[dict]:
    """Some passages by chance. Very short ones say too little for a question."""
    return connection.execute(
        """
        select version_id, position, heading, body, 1.0 as likeness
        from passage
        where tenant_id = %s and version_id = any(%s) and length(body) >= 40
        order by random()
        limit %s
        """,
        [tenant_id, version_ids, count],
    ).fetchall()


def find_sources_in_snapshot(
    connection: Connection, tenant_id: UUID, snapshot_id: UUID, question: Question
) -> set[UUID]:
    """Tries a snapshot that is not live yet. Only the search tests use this."""
    rows = connection.execute(
        "select version_id from snapshot_part where tenant_id = %s and snapshot_id = %s",
        [tenant_id, snapshot_id],
    ).fetchall()
    version_ids = [row["version_id"] for row in rows]
    return {row["source_id"] for row in find_passages(connection, tenant_id, version_ids, question)}
