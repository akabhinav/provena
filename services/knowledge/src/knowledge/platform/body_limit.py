"""Refuses very large requests before they fill the disk or the memory."""

from starlette.exceptions import HTTPException
from starlette.types import ASGIApp, Message, Receive, Scope, Send

# A file may have 25 MB. The rest is room for the form around it.
LARGEST_BODY = 27 * 1024 * 1024


class BodyLimit:
    """Counts the bytes while they arrive, because a sender may name a wrong length or none."""

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        """Passes the request on, and breaks it off at the limit."""
        size = 0

        async def counted() -> Message:
            nonlocal size
            message = await receive()
            size += len(message.get("body", b""))
            if size > LARGEST_BODY:
                raise HTTPException(status_code=413, detail="This is too large")
            return message

        await self.app(scope, counted if scope["type"] == "http" else receive, send)
