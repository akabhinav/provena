"""A practice app for notes where a person has to sign in. It is an MCP server with a sign-in server of its own.

It is strict in the way real ones are: a code works once, and so does a refresh token.
"""

import base64
import hashlib
import secrets
from html import escape
from urllib.parse import parse_qsl, urlencode

from fastapi import APIRouter, HTTPException, Request
from fastapi.responses import HTMLResponse, JSONResponse, Response

router = APIRouter(include_in_schema=False)
CLIENTS: dict[str, list[str]] = {}
CODES: dict[str, dict] = {}
ACCESS: set[str] = set()
REFRESH: set[str] = set()
NOTES: list[str] = ["Buy milk"]
SECONDS = 3600
TOOLS = [
    {
        "name": "list-notes",
        "description": "Lists all notes",
        "inputSchema": {"type": "object", "properties": {}},
    },
    {
        "name": "add-note",
        "description": "Adds a note",
        "inputSchema": {
            "type": "object",
            "properties": {"text": {"type": "string"}},
            "required": ["text"],
        },
    },
]


def _base(request: Request) -> str:
    return str(request.base_url).rstrip("/")


@router.get("/.well-known/oauth-protected-resource/notes/mcp")
def about_app(request: Request) -> dict:
    base = _base(request)
    return {
        "resource": f"{base}/notes/mcp",
        "authorization_servers": [base],
        "scopes_supported": ["notes"],
    }


@router.get("/.well-known/oauth-authorization-server")
def about_sign_in(request: Request) -> dict:
    base = _base(request)
    return {
        "issuer": base,
        "authorization_endpoint": f"{base}/notes/sign-in",
        "token_endpoint": f"{base}/notes/token",
        "registration_endpoint": f"{base}/notes/register",
        "code_challenge_methods_supported": ["S256"],
        "authorization_response_iss_parameter_supported": True,
    }


@router.post("/notes/register", status_code=201)
async def register(request: Request) -> dict:
    wanted = await request.json()
    client_id = f"client-{secrets.token_hex(4)}"
    CLIENTS[client_id] = wanted["redirect_uris"]
    return {"client_id": client_id, "redirect_uris": wanted["redirect_uris"]}


@router.get("/notes/sign-in")
def sign_in(
    request: Request, client_id: str, redirect_uri: str, state: str, code_challenge: str, resource: str
) -> HTMLResponse:
    if redirect_uri not in CLIENTS.get(client_id, []) or resource != f"{_base(request)}/notes/mcp":
        raise HTTPException(400, "Unknown client, or an address that was not registered")
    code = secrets.token_urlsafe()
    CODES[code] = {"client": client_id, "back": redirect_uri, "challenge": code_challenge}
    yes = f"{redirect_uri}?{urlencode({'code': code, 'state': state, 'iss': _base(request)})}"
    no = f"{redirect_uri}?{urlencode({'error': 'access_denied', 'state': state, 'iss': _base(request)})}"
    return HTMLResponse(
        "<h1>Notes</h1><p>Provena wants to read and write your notes.</p>"
        f'<a href="{escape(yes)}">Allow</a> <a href="{escape(no)}">Refuse</a>'
    )


@router.post("/notes/token")
async def token(request: Request) -> Response:
    form = dict(parse_qsl((await request.body()).decode()))
    if form["grant_type"] == "authorization_code":
        digest = hashlib.sha256(form["code_verifier"].encode()).digest()
        proof = base64.urlsafe_b64encode(digest).rstrip(b"=").decode()
        wanted = {"client": form["client_id"], "back": form["redirect_uri"], "challenge": proof}
        is_good = CODES.pop(form["code"], None) == wanted
    else:
        is_good = form["refresh_token"] in REFRESH
        REFRESH.discard(form["refresh_token"])
    if not is_good:
        return JSONResponse({"error": "invalid_grant"}, 400)
    access, fresh = secrets.token_urlsafe(), secrets.token_urlsafe()
    ACCESS.add(access)
    REFRESH.add(fresh)
    return JSONResponse(
        {"access_token": access, "refresh_token": fresh, "expires_in": SECONDS, "token_type": "Bearer"}
    )


@router.post("/notes/control")
async def control(request: Request) -> dict:
    """Lets a test choose how long new tokens live, or take all rights away."""
    global SECONDS
    wanted = await request.json()
    SECONDS = wanted.get("seconds", SECONDS)
    if wanted.get("forget"):
        ACCESS.clear()
        REFRESH.clear()
    return {"notes": NOTES}


@router.post("/notes/mcp")
async def mcp(request: Request) -> Response:
    if request.headers.get("authorization", "").removeprefix("Bearer ") not in ACCESS:
        place = f"{_base(request)}/.well-known/oauth-protected-resource/notes/mcp"
        return Response(status_code=401, headers={"WWW-Authenticate": f'Bearer resource_metadata="{place}"'})
    message = await request.json()
    if "id" not in message:
        return Response(status_code=202)
    result = _answer(message["method"], message.get("params", {}))
    return JSONResponse({"jsonrpc": "2.0", "id": message["id"], "result": result})


def _answer(method: str, params: dict) -> dict:
    if method == "initialize":
        return {
            "protocolVersion": params["protocolVersion"],
            "capabilities": {"tools": {}},
            "serverInfo": {"name": "Notes", "version": "1"},
        }
    if method == "tools/list":
        return {"tools": TOOLS}
    if method == "tools/call" and params["name"] == "add-note":
        NOTES.append(params["arguments"]["text"])
    return {"content": [{"type": "text", "text": "\n".join(NOTES)}]}
