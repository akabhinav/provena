"""What people see and send for collections."""

from datetime import datetime
from uuid import UUID

from pydantic import Field

from knowledge.platform.models import Contract
from knowledge.website.models import LoadPlan, Website


class NewCollection(Contract):
    """A new collection. Agents name it by its short name."""

    name: str = Field(pattern=r"^[a-z][a-z0-9-]{1,62}$")
    description: str = Field(default="", max_length=500)
    readers: list[str] = []


class ChangeCollection(Contract):
    """A new description and a new list of roles that may read the collection."""

    description: str = Field(max_length=500)
    readers: list[str]


class Collection(Contract):
    """One line in the list of collections."""

    collection_id: UUID
    name: str
    description: str
    readers: list[str]
    sources: int
    passages: int
    is_loading: bool


class Source(Contract):
    """A document or a page in a collection."""

    source_id: UUID
    kind: str
    title: str
    link: str
    readers: list[str]
    problem: str | None
    loaded_at: datetime | None
    website_id: UUID | None


class Snapshot(Contract):
    """One load of a collection. A refused one never went live."""

    snapshot_id: UUID
    status: str
    problems: list[str]
    created_at: datetime
    is_live: bool


class SearchTest(Contract):
    """A question that must find one source."""

    test_id: UUID
    question: str
    source_id: UUID


class CollectionView(Contract):
    """A collection with everything in it."""

    collection: Collection
    sources: list[Source]
    snapshots: list[Snapshot]
    tests: list[SearchTest]
    websites: list[Website]
    plan: LoadPlan | None


class NewPage(Contract):
    """The address of a web page to load."""

    address: str = Field(pattern=r"^https?://\S+$", max_length=2000)


class ChangeReaders(Contract):
    """The roles that may read one source. An empty list means "as the collection"."""

    readers: list[str]


class NewSearchTest(Contract):
    """A question, and the source that it must find."""

    question: str = Field(min_length=3, max_length=500)
    source_id: UUID
