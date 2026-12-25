"""Lets the test bench ask the judge."""

from typing import Annotated

from fastapi import APIRouter, Depends

from knowledge.judging import person, scoring, service
from knowledge.judging.models import (
    JudgeAnswer,
    JudgeQuestion,
    MessageAnswer,
    MessageQuestion,
    ScoreAnswer,
    ScoreQuestion,
)
from knowledge.platform.security import Caller, read_internal_caller

router = APIRouter()


@router.post("/internal/judge")
def judge(
    caller: Annotated[Caller, Depends(read_internal_caller)], question: JudgeQuestion
) -> JudgeAnswer:
    """Scores one answer."""
    return service.judge(caller, question)


@router.post("/internal/score")
def score(
    caller: Annotated[Caller, Depends(read_internal_caller)], question: ScoreQuestion
) -> ScoreAnswer:
    """Measures one run of an agent."""
    return scoring.score(caller, question)


@router.post("/internal/next-message")
def next_message(
    caller: Annotated[Caller, Depends(read_internal_caller)], question: MessageQuestion
) -> MessageAnswer:
    """What a played person says next to an agent."""
    return person.speak(caller, question)
