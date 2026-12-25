"""Questions and answers of a search."""

from pydantic import Field

from knowledge.platform.models import Contract


class SearchQuestion(Contract):
    """A search in some collections. The rights of the person come from the token."""

    collections: list[str] = Field(min_length=1, max_length=50)
    query: str = Field(min_length=1, max_length=4000)
    limit: int = Field(default=6, ge=1, le=20)


class SampleQuestion(Contract):
    """Asks for some passages of one collection, to write test cases about them."""

    collection: str = Field(min_length=1)
    count: int = Field(default=8, ge=1, le=20)


class Passage(Contract):
    """A piece of a document, with an ID that an answer can cite."""

    id: str
    title: str
    link: str
    text: str
    score: float


class SearchAnswer(Contract):
    """Best passages first. An empty list means that nothing fits."""

    passages: list[Passage]
