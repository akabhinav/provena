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


class AskedMetric(Contract):
    """One thing to measure, and what it means."""

    name: str = Field(min_length=2, max_length=40)
    rule: str = Field(min_length=3, max_length=2000)


class ScoreQuestion(Contract):
    """A finished run of an agent, and what shall be measured in it."""

    metrics: list[AskedMetric] = Field(min_length=1, max_length=12)
    input: str = Field(max_length=100_000)
    work: str = Field(max_length=100_000)
    answer: str = Field(max_length=100_000)


class Line(Contract):
    """Something that was said in a talk."""

    is_from_person: bool
    text: str = Field(max_length=50_000)


class MessageQuestion(Contract):
    """A person to play, and the talk so far."""

    who: str = Field(min_length=2, max_length=1000)
    goal: str = Field(min_length=2, max_length=1000)
    talk: list[Line] = Field(min_length=1, max_length=40)


class MessageAnswer(Contract):
    """What the person says next. A person who is done says nothing more."""

    is_done: bool
    message: str = ""


class AppQuestion(Contract):
    """A call to an app that shall be played, and what the played apps answered before."""

    tool: str = Field(min_length=1, max_length=200)
    does: str = Field(max_length=5000)
    values: dict
    earlier: dict


class AppAnswer(Contract):
    """What the played app answers."""

    answer: dict


class Points(Contract):
    """Points from 0 to 10. None means that the metric does not fit this run."""

    name: str
    points: int | None = Field(ge=0, le=10)
    reason: str = Field(min_length=1)


class ScoreAnswer(Contract):
    """The points for every metric that was asked for."""

    scores: list[Points]
