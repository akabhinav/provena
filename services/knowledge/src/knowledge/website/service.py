"""Keeps whole websites in a collection, and brings them up to date."""

from collections.abc import Callable
from uuid import UUID

from psycopg.errors import UniqueViolation

from knowledge.collection import service as collections
from knowledge.collection.models import CollectionView
from knowledge.loading import queue
from knowledge.loading.web import PageError
from knowledge.platform.audit import add_audit
from knowledge.platform.database import tenant_transaction
from knowledge.platform.errors import KnownError, invalid, not_found
from knowledge.platform.security import Caller
from knowledge.website import repository
from knowledge.website.crawler import Found, PageStore, Walk
from knowledge.website.models import NewWebsite
from knowledge.website.rules import clean

LONGEST_TITLE = 200


def add(caller: Caller, collection_id: UUID, new: NewWebsite) -> CollectionView:
    """Keeps the address and asks a worker to walk through the site."""
    address = clean(new.address)
    if address is None:
        raise invalid("This is not a web address")
    collections.read(caller, collection_id)
    wanted = NewWebsite(address=address, most_pages=new.most_pages)
    try:
        with tenant_transaction(caller.tenant_id) as connection:
            website_id = repository.add(connection, caller.tenant_id, collection_id, wanted)
            queue.add(connection, caller.tenant_id, collection_id)
            add_audit(connection, caller, "website.add", str(website_id))
    except UniqueViolation as error:
        raise KnownError(409, "website_known", "This website is already here") from error
    return collections.read(caller, collection_id)


def delete(caller: Caller, website_id: UUID) -> None:
    """Removes a website. Its pages are gone from the live snapshot at once."""
    with tenant_transaction(caller.tenant_id) as connection:
        if not repository.delete(connection, caller.tenant_id, website_id):
            raise not_found("The website")
        add_audit(connection, caller, "website.delete", str(website_id))


def change_plan(caller: Caller, collection_id: UUID, days: int | None) -> CollectionView:
    """Loads a collection again by itself every so many days."""
    collections.read(caller, collection_id)
    with tenant_transaction(caller.tenant_id) as connection:
        repository.change_plan(connection, caller.tenant_id, collection_id, days)
        add_audit(connection, caller, "collection.plan", str(collection_id))
    return collections.read(caller, collection_id)


def walk_all(
    tenant_id: UUID, collection_id: UUID, store: PageStore, still_working: Callable[[], None]
) -> None:
    """Finds the pages of all websites of a collection. The pages stay in the store for a while."""
    with tenant_transaction(tenant_id) as connection:
        websites = repository.find_all(connection, tenant_id, collection_id)
    for website in websites:
        try:
            found = Walk(website["address"], website["most_pages"], store).run(still_working)
        except PageError as error:
            # The site may be down for an hour. What we know of it stays.
            with tenant_transaction(tenant_id) as connection:
                repository.set_result(connection, tenant_id, website["website_id"], str(error))
        else:
            _save(tenant_id, website, found)


def _save(tenant_id: UUID, website: dict, found: Found) -> None:
    titles = {link: title[:LONGEST_TITLE] for link, title in found.titles.items()}
    note = f"The website has more than {website['most_pages']} pages" if found.is_cut else None
    with tenant_transaction(tenant_id) as connection:
        repository.save_pages(connection, tenant_id, website, titles)
        keep = [*titles, *found.silent]
        repository.remove_pages(connection, tenant_id, website["website_id"], keep)
        repository.set_result(connection, tenant_id, website["website_id"], note)
