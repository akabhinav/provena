"""A small practice app for nine parts of a company: people, IT, buying, customers and more.

It is made from the tables in business_data.py, so a new tool is one more line there.
"""

from collections.abc import Callable
from inspect import Parameter, Signature
from typing import Annotated

from fastapi import FastAPI, Header, HTTPException
from pydantic import create_model

from simulators.business_data import ACTIONS, LISTS, LOOK_UPS
from simulators.carrier import router as carrier
from simulators.control import add_control, lose_answer, misbehave
from simulators.notes import router as notes
from simulators.order_data import ORDER_ACTIONS, ORDER_LOOK_UPS, status_of
from simulators.website import router as website
from simulators.whatsapp import router as whatsapp

API_KEY = "business-local-key"
app = FastAPI(title="Business app", version="1.0.0")
mood = add_control(app)
app.include_router(carrier)
app.include_router(notes)
app.include_router(website)
app.include_router(whatsapp)
DONE: dict[str, dict] = {}
Key = Annotated[str | None, Header(include_in_schema=False)]


def _sign_in(key: str | None) -> None:
    if key != API_KEY:
        raise HTTPException(401, "Wrong key")


def _with_fields(handler: Callable, **fields: Parameter) -> Callable:
    """Gives a handler named parameters, so that they stand in the OpenAPI file."""
    key = Parameter("x_api_key", Parameter.KEYWORD_ONLY, default=None, annotation=Key)
    handler.__signature__ = Signature([*fields.values(), key])  # type: ignore[attr-defined]
    return handler


def _field(name: str, kind: object, **options: object) -> Parameter:
    return Parameter(name, Parameter.KEYWORD_ONLY, annotation=kind, **options)


def _add_look_up(tool: str, summary: str, key: str, records: dict[str, dict]) -> None:
    async def look_up(x_api_key: str | None = None, **values: str) -> dict:
        await misbehave(mood)
        _sign_in(x_api_key)
        if values[key] not in records:
            raise HTTPException(404, f"There is no record {values[key]}")
        return records[values[key]]

    path = f"/{tool.replace('.', '/')}/{{{key}}}"
    app.get(path, operation_id=tool, summary=summary)(_with_fields(look_up, key=_field(key, str)))


def _add_list(tool: str, summary: str, filters: dict[str, type], answer: dict) -> None:
    async def list_all(x_api_key: str | None = None, **_values: object) -> dict:
        await misbehave(mood)
        _sign_in(x_api_key)
        return answer

    fields = {name: _field(name, kind | None, default=None) for name, kind in filters.items()}
    app.get(f"/{tool.replace('.', '/')}", operation_id=tool, summary=summary)(_with_fields(list_all, **fields))


def _add_action(tool: str, summary: str, fields: dict[str, type]) -> None:
    async def act(body: object, idempotency_key: str, x_api_key: str | None = None) -> dict:
        await misbehave(mood)
        _sign_in(x_api_key)
        if idempotency_key not in DONE:
            DONE[idempotency_key] = {"id": f"DONE-{len(DONE) + 1}", "status": "done", "tool": tool, **body.model_dump()}
        lose_answer(mood)
        return DONE[idempotency_key]

    name = "".join(word.title() for word in tool.replace(".", "_").split("_"))
    body = create_model(name, **{field: (kind, ...) for field, kind in fields.items()})
    act = _with_fields(act, body=_field("body", body), key=_field("idempotency_key", Annotated[str, Header()]))
    look_up = {"x-provena-look-up": "/done/{call_id}"}
    app.post(f"/{tool.replace('.', '/')}", operation_id=tool, summary=summary, openapi_extra=look_up)(act)


for name, (summary, key, records) in (LOOK_UPS | ORDER_LOOK_UPS).items():
    _add_look_up(name, summary, key, records)
for name, (summary, filters, answer) in LISTS.items():
    _add_list(name, summary, filters, answer)
for name, (summary, fields) in (ACTIONS | ORDER_ACTIONS).items():
    _add_action(name, summary, fields)


@app.get("/order_requests/status/{request_id}", operation_id="order_requests.status")
async def order_status(request_id: str, x_api_key: Key = None) -> dict:
    """Reads what really happened for a large order"""
    await misbehave(mood)
    _sign_in(x_api_key)
    return status_of(request_id, list(DONE.values()))


@app.get("/done/{key}", include_in_schema=False)
def find_done(key: str, x_api_key: Key = None) -> dict:
    _sign_in(x_api_key)
    if key not in DONE:
        raise HTTPException(404, "Nothing happened with this key")
    return DONE[key]


@app.get("/done", include_in_schema=False)
def all_done() -> list[dict]:
    """Only tests use this: it shows what really happened."""
    return list(DONE.values())
