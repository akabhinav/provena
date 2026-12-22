"""Lets a test make a simulator misbehave."""

import asyncio

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel


class Mood(BaseModel):
    """How the simulator behaves from now on."""

    fail: int = 0
    slow: float = 0
    # The app does the work, but its answer is lost on the way back.
    lose_answers: int = 0


def add_control(app: FastAPI) -> Mood:
    """Adds the address that changes the mood."""
    mood = Mood()

    @app.post("/control", include_in_schema=False)
    def control(new: Mood) -> Mood:
        for field, value in new.model_dump().items():
            setattr(mood, field, value)
        return mood

    return mood


async def misbehave(mood: Mood) -> None:
    """Waits or fails before the real work starts."""
    if mood.slow:
        await asyncio.sleep(mood.slow)
    if mood.fail:
        mood.fail -= 1
        raise HTTPException(503, "The simulator was told to fail")


def lose_answer(mood: Mood) -> None:
    """Fails after the real work is done."""
    if mood.lose_answers:
        mood.lose_answers -= 1
        raise HTTPException(502, "The answer was lost")
