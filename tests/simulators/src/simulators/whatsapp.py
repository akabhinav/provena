"""Plays the part of Meta that sends WhatsApp messages. It only remembers what it was asked to send."""

from fastapi import APIRouter, HTTPException, Request

router = APIRouter(include_in_schema=False)
SENT: dict[str, list[dict]] = {}


@router.post("/whatsapp/{account}/messages")
async def send(account: str, request: Request) -> dict:
    if request.headers.get("authorization") != f"Bearer token-of-{account}":
        raise HTTPException(401, "Invalid access token")
    SENT.setdefault(account, []).append(await request.json())
    return {"messaging_product": "whatsapp", "messages": [{"id": f"wamid.{len(SENT[account])}"}]}


@router.get("/whatsapp/{account}/sent")
def sent(account: str) -> list[dict]:
    return SENT.get(account, [])
