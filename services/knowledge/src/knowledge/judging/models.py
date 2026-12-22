"""Questions and answers of the judge."""

from pydantic import Field

from knowledge.platform.models import Contract


class JudgeQuestion(Contract):
    """An answer of an agent, and the rule that it must follow."""

    rule: str = Field(min_length=3, max_length=2000)
    input: str = Field(max_length=50_000)
    answer: str = Field(max_length=50_000)


class JudgeAnswer(Contract):
    """The verdict, with its reason."""

    is_right: bool
    reason: str
