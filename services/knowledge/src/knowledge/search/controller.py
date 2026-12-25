"""Lets agents and people search."""

from typing import Annotated

from fastapi import APIRouter, Depends

from knowledge.platform.security import Caller, read_caller, read_internal_caller
from knowledge.search import service
from knowledge.search.models import SampleQuestion, SearchAnswer, SearchQuestion

router = APIRouter()


@router.post("/internal/search")
def search_for_agent(
    caller: Annotated[Caller, Depends(read_internal_caller)], question: SearchQuestion
) -> SearchAnswer:
    """A search by an agent, with the rights of the person it works for."""
    return service.search(caller, question)


@router.post("/v1/search")
def search_for_person(
    caller: Annotated[Caller, Depends(read_caller)], question: SearchQuestion
) -> SearchAnswer:
    """The same search for a person who tries out a collection."""
    return service.search(caller, question)


@router.post("/internal/samples")
def pick_samples(
    caller: Annotated[Caller, Depends(read_internal_caller)], question: SampleQuestion
) -> SearchAnswer:
    """Some passages that this person may read, picked by chance."""
    return service.pick_samples(caller, question)
