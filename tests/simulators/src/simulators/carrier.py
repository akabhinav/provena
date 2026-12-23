"""The agent of a carrier on another platform. It speaks version 1.0 of the Agent2Agent protocol."""

import re
from uuid import uuid4

from fastapi import APIRouter, HTTPException, Request

SECRET = "Bearer carrier-local-key"
MOST_BOXES = 500
router = APIRouter(prefix="/carrier", include_in_schema=False)
TASKS: dict[str, dict] = {}
BY_MESSAGE: dict[str, str] = {}


@router.get("/.well-known/agent-card.json")
def card(request: Request) -> dict:
    place = {
        "url": f"{request.base_url}carrier/a2a",
        "protocolBinding": "JSONRPC",
        "protocolVersion": "1.0",
    }
    skill = {
        "id": "pickup",
        "name": "Book a pickup",
        "description": "Needs boxes, city and date.",
        "tags": ["pickup"],
    }
    return {
        "name": "Sahyadri Carrier",
        "description": "Picks up goods in all of India.",
        "version": "1",
        "supportedInterfaces": [place],
        "capabilities": {},
        "defaultInputModes": ["text/plain"],
        "defaultOutputModes": ["text/plain"],
        "skills": [skill],
    }


@router.post("/a2a")
async def answer(request: Request) -> dict:
    if request.headers.get("authorization") != SECRET:
        raise HTTPException(401, "Wrong secret")
    body = await request.json()
    result = (
        _start(body["params"]) if body["method"] == "SendMessage" else _look(body["params"]["id"])
    )
    return {"jsonrpc": "2.0", "id": body["id"], "result": result}


def _start(params: dict) -> dict:
    """The same message twice is one task."""
    message = params["message"]
    if message["messageId"] not in BY_MESSAGE:
        task_id = str(uuid4())
        BY_MESSAGE[message["messageId"]] = task_id
        boxes = int(re.search(r"(\d+) boxes", message["parts"][0]["text"])[1])
        TASKS[task_id] = {
            "id": task_id,
            "contextId": task_id,
            "boxes": boxes,
            "number": f"C-{len(TASKS) + 1}",
        }
    task = TASKS[BY_MESSAGE[message["messageId"]]]
    return {"task": _view(task, "WORKING", "We look for a truck.")}


def _look(task_id: str) -> dict:
    task = TASKS[task_id]
    if task["boxes"] > MOST_BOXES:
        return _view(task, "REJECTED", f"We have no truck for more than {MOST_BOXES} boxes.")
    price = 1000 + 80 * task["boxes"]
    text = f"Booked. The number is {task['number']} and the price is {price} INR."
    return _view(task, "COMPLETED", "") | {
        "artifacts": [{"artifactId": "answer", "parts": [{"text": text}]}]
    }


def _view(task: dict, state: str, text: str) -> dict:
    said = {
        "message": {
            "messageId": f"{task['id']}-{state}",
            "role": "ROLE_AGENT",
            "parts": [{"text": text}],
        }
    }
    return {
        "id": task["id"],
        "contextId": task["contextId"],
        "status": {"state": f"TASK_STATE_{state}"} | said,
    }
