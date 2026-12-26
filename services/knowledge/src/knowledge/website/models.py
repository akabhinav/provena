"""What people see and send for whole websites."""

from datetime import datetime
from typing import Literal
from uuid import UUID

from pydantic import Field

from knowledge.platform.models import Contract


class NewWebsite(Contract):
    """Everything below this address belongs to it, up to a number of pages."""

    address: str = Field(pattern=r"^https?://\S+$", max_length=2000)
    most_pages: int = Field(default=100, ge=1, le=1000)


class Website(Contract):
    """A website, and how the last walk through it went."""

    website_id: UUID
    address: str
    most_pages: int
    pages: int
    problem: str | None
    read_at: datetime | None


class ChangePlan(Contract):
    """How often a collection is loaded again by itself. Nothing means never."""

    days: Literal[1, 7, 30] | None


class LoadPlan(Contract):
    """The next load that nobody has to ask for."""

    days: int
    next_at: datetime
