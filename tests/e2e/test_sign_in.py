"""An app where a person signs in: Provena introduces itself, and keeps the rights alive by itself."""

import re
from collections.abc import Iterator
from html import unescape
from urllib.parse import parse_qsl, urlsplit
from uuid import uuid4

import pytest
from people import BUSINESS_ADDRESS, BUSINESS_SIMULATOR, TOOLS, Person, http


def wanted() -> dict:
    return {"name": f"notes_{uuid4().hex[:6]}", "kind": "MCP", "address": f"{BUSINESS_ADDRESS}/notes/mcp"}


def answer_at_the_app(address: str, choice: str) -> dict:
    """What a browser would bring back after a click."""
    page = http.get(address).raise_for_status().text
    link = unescape(re.search(rf'href="([^"]*)">{choice}<', page)[1])
    return dict(parse_qsl(urlsplit(link).query))


@pytest.fixture
def notes(dev) -> Iterator[dict]:
    page = dev.post(f"{TOOLS}/v1/connections/sign-in", wanted())
    connection = dev.post(f"{TOOLS}/v1/connections/sign-in/finish", answer_at_the_app(page["address"], "Allow"))
    yield connection
    http.post(f"{BUSINESS_SIMULATOR}/notes/control", json={"seconds": 3600})
    dev.ask("DELETE", f"{TOOLS}/v1/connections/{connection['connectionId']}")


def tools_of(who: Person, connection: dict) -> list[str]:
    return [tool["name"] for tool in who.get(f"{TOOLS}/v1/tools") if tool["connectionId"] == connection["connectionId"]]


def read_again(who: Person, connection: dict):
    """Reading the tools again needs a token that works."""
    return who.ask("POST", f"{TOOLS}/v1/connections/{connection['connectionId']}/import", {})


def test_an_admin_connects_an_app_without_any_key(dev, asha, notes):
    assert notes["isSignedIn"] and not notes["needsSignIn"]
    assert tools_of(asha, notes) == [f"{notes['name']}.add_note", f"{notes['name']}.list_notes"]
    assert "oken" not in dev.ask("GET", f"{TOOLS}/v1/connections").text


def test_an_old_token_is_changed_for_a_new_one(dev, notes):
    http.post(f"{BUSINESS_SIMULATOR}/notes/control", json={"seconds": 1})
    # Each token now ends at once, and each refresh token works only one time.
    page = dev.post(f"{TOOLS}/v1/connections/{notes['connectionId']}/sign-in")
    dev.post(f"{TOOLS}/v1/connections/sign-in/finish", answer_at_the_app(page["address"], "Allow"))
    for _ in range(3):
        assert read_again(dev, notes).is_success


def test_when_the_rights_end_an_admin_signs_in_again_and_the_tools_stay(dev, asha, notes):
    tools = tools_of(asha, notes)
    http.post(f"{BUSINESS_SIMULATOR}/notes/control", json={"seconds": 1})
    page = dev.post(f"{TOOLS}/v1/connections/{notes['connectionId']}/sign-in")
    dev.post(f"{TOOLS}/v1/connections/sign-in/finish", answer_at_the_app(page["address"], "Allow"))
    http.post(f"{BUSINESS_SIMULATOR}/notes/control", json={"seconds": 3600, "forget": True})

    answer = read_again(dev, notes)
    assert answer.status_code == 409 and answer.json()["code"] == "sign_in_again"
    mine = next(one for one in dev.get(f"{TOOLS}/v1/connections") if one["connectionId"] == notes["connectionId"])
    assert mine["needsSignIn"]

    page = dev.post(f"{TOOLS}/v1/connections/{notes['connectionId']}/sign-in")
    dev.post(f"{TOOLS}/v1/connections/sign-in/finish", answer_at_the_app(page["address"], "Allow"))
    assert read_again(dev, notes).is_success
    assert tools_of(asha, notes) == tools


def test_a_sign_in_works_once_and_only_for_the_one_who_began(dev, lena, asha):
    page = dev.post(f"{TOOLS}/v1/connections/sign-in", wanted())
    back = answer_at_the_app(page["address"], "Allow")
    finish = f"{TOOLS}/v1/connections/sign-in/finish"
    assert lena.ask("POST", finish, back).status_code == 400
    assert asha.ask("POST", finish, back).status_code == 403
    assert dev.ask("POST", finish, back | {"iss": "https://evil.example"}).status_code == 400
    assert dev.ask("POST", finish, back).status_code == 400, "the wrong answer has used up this sign-in"


def test_nothing_is_connected_when_the_person_says_no(dev):
    page = dev.post(f"{TOOLS}/v1/connections/sign-in", wanted())
    answer = dev.ask("POST", f"{TOOLS}/v1/connections/sign-in/finish", answer_at_the_app(page["address"], "Refuse"))
    assert "You said no" in answer.json()["message"]


def test_only_admins_connect_apps(asha):
    assert asha.ask("POST", f"{TOOLS}/v1/connections/sign-in", wanted()).status_code == 403
