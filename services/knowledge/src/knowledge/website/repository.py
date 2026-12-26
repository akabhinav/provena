"""Stores websites, their pages, and when a collection is loaded by itself."""

from uuid import UUID, uuid4

from knowledge.platform.database import Connection
from knowledge.website.models import NewWebsite


def add(connection: Connection, tenant_id: UUID, collection_id: UUID, new: NewWebsite) -> UUID:
    """Saves a website. Its pages come with the next load."""
    website_id = uuid4()
    connection.execute(
        """
        insert into website (tenant_id, website_id, collection_id, address, most_pages)
        values (%s, %s, %s, %s, %s)
        """,
        [tenant_id, website_id, collection_id, new.address, new.most_pages],
    )
    return website_id


def find_all(connection: Connection, tenant_id: UUID, collection_id: UUID) -> list[dict]:
    """The websites of a collection."""
    return connection.execute(
        """
        select w.website_id, w.address, w.most_pages, w.problem, w.read_at,
               (select count(*) from source s
                where s.tenant_id = w.tenant_id and s.website_id = w.website_id) as pages
        from website w
        where w.tenant_id = %s and w.collection_id = %s
        order by w.address
        """,
        [tenant_id, collection_id],
    ).fetchall()


def delete(connection: Connection, tenant_id: UUID, website_id: UUID) -> bool:
    """Removes a website with all its pages. Returns false if there is no such website."""
    result = connection.execute(
        "delete from website where tenant_id = %s and website_id = %s", [tenant_id, website_id]
    )
    return result.rowcount == 1


def set_result(
    connection: Connection, tenant_id: UUID, website_id: UUID, problem: str | None
) -> None:
    """Shows people how the last walk went."""
    connection.execute(
        """
        update website set problem = %s, read_at = now()
        where tenant_id = %s and website_id = %s
        """,
        [problem, tenant_id, website_id],
    )


def save_pages(
    connection: Connection, tenant_id: UUID, website: dict, titles: dict[str, str]
) -> None:
    """Adds new pages, and gives known ones their newest title."""
    known = connection.execute(
        "select link, title from source where tenant_id = %s and website_id = %s",
        [tenant_id, website["website_id"]],
    ).fetchall()
    old = {row["link"]: row["title"] for row in known}
    place = [tenant_id, website["website_id"]]
    with connection.cursor() as cursor:
        cursor.executemany(
            "update source set title = %s where tenant_id = %s and website_id = %s and link = %s",
            [
                [title, *place, link]
                for link, title in titles.items()
                if link in old and old[link] != title
            ],
        )
        cursor.executemany(
            """
            insert into source
              (tenant_id, website_id, source_id, collection_id, kind, title, link)
            select w.tenant_id, w.website_id, %s, w.collection_id, 'PAGE', %s, %s
            from website w where w.tenant_id = %s and w.website_id = %s
            """,
            [[uuid4(), title, link, *place] for link, title in titles.items() if link not in old],
        )


def remove_pages(
    connection: Connection, tenant_id: UUID, website_id: UUID, keep: list[str]
) -> None:
    """Removes pages that the site has no more. One that a search test needs stays, with a note."""
    connection.execute(
        """
        delete from source s
        where s.tenant_id = %s and s.website_id = %s and s.link <> all(%s)
          and not exists (select 1 from search_test t
                          where t.tenant_id = s.tenant_id and t.source_id = s.source_id)
        """,
        [tenant_id, website_id, keep],
    )


def find_plan(connection: Connection, tenant_id: UUID, collection_id: UUID) -> dict | None:
    """When this collection is loaded by itself."""
    return connection.execute(
        "select days, next_at from load_plan where tenant_id = %s and collection_id = %s",
        [tenant_id, collection_id],
    ).fetchone()


def change_plan(
    connection: Connection, tenant_id: UUID, collection_id: UUID, days: int | None
) -> None:
    """Without days, the collection is loaded only when a person asks."""
    connection.execute(
        "delete from load_plan where tenant_id = %s and collection_id = %s",
        [tenant_id, collection_id],
    )
    if days is not None:
        connection.execute(
            """
            insert into load_plan (tenant_id, collection_id, days, next_at)
            values (%s, %s, %s, now() + make_interval(days => %s))
            """,
            [tenant_id, collection_id, days, days],
        )
