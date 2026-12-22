"""Lets the test bench ask the judge."""

from typing import Annotated

from fastapi import APIRouter, Depends

from knowledge.judging import service
from knowledge.judging.models import JudgeAnswer, JudgeQuestion
from knowledge.platform.security import Caller, read_internal_caller

router = APIRouter()


@router.post("/internal/judge")
def judge(
    caller: Annotated[Caller, Depends(read_internal_caller)], question: JudgeQuestion
) -> JudgeAnswer:
    """Scores one answer."""
    return service.judge(caller, question)
