"""Lets people add whole websites, and say how often a collection is loaded."""

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends

from knowledge.collection.models import CollectionView
from knowledge.platform.security import Caller, require_role
from knowledge.website import service
from knowledge.website.models import ChangePlan, NewWebsite

router = APIRouter()
Editor = Annotated[Caller, Depends(require_role("builder", "admin"))]


@router.post("/v1/collections/{collection_id}/websites", status_code=201)
def add(caller: Editor, collection_id: UUID, new: NewWebsite) -> CollectionView:
    """Adds a website with all its pages."""
    return service.add(caller, collection_id, new)


@router.delete("/v1/websites/{website_id}", status_code=204)
def delete(caller: Editor, website_id: UUID) -> None:
    """Removes a website with all its pages."""
    service.delete(caller, website_id)


@router.put("/v1/collections/{collection_id}/plan")
def change_plan(caller: Editor, collection_id: UUID, new: ChangePlan) -> CollectionView:
    """Changes how often a collection is loaded by itself."""
    return service.change_plan(caller, collection_id, new.days)
