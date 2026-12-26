"""An admin invites people, gives them roles and takes their access away."""

from uuid import uuid4

from people import STUDIO, http, wait_for

PEOPLE = f"{STUDIO}/v1/company/people"


def test_a_colleague_is_invited_changed_and_blocked(dev):
    email = f"ravi.{uuid4().hex[:6]}@example.com"
    ravi = dev.post(PEOPLE, {"firstName": "Ravi", "lastName": "Nair", "email": email, "roles": ["builder"]})
    assert (ravi["name"], ravi["roles"], ravi["isActive"]) == ("Ravi Nair", ["builder"], True)
    assert not ravi["hasChosenPassword"]
    wait_for(lambda: _mails_to(email) == 1)
    again = dev.ask("POST", PEOPLE, {"firstName": "R", "lastName": "N", "email": email, "roles": []})
    assert again.json()["code"] == "email_taken"

    address = f"{PEOPLE}/{ravi['userId']}"
    assert dev.put(address, {"roles": ["manager"], "isActive": True})["roles"] == ["manager"]
    blocked = dev.put(address, {"roles": [], "isActive": False})
    assert (blocked["roles"], blocked["isActive"]) == ([], False)
    assert ravi["userId"] in [person["userId"] for person in dev.get(PEOPLE)["people"]]


def test_nobody_reaches_people_of_another_company(dev, lena):
    asha = next(person for person in dev.get(PEOPLE)["people"] if person["email"] == "asha@example.com")
    assert asha["userId"] not in [person["userId"] for person in lena.get(PEOPLE)["people"]]
    change = lena.ask("PUT", f"{PEOPLE}/{asha['userId']}", {"roles": [], "isActive": False})
    assert change.status_code == 404
    assert lena.ask("POST", f"{PEOPLE}/{asha['userId']}/invitation").status_code == 404


def test_rights_that_cannot_be_given_or_taken(asha, dev):
    assert asha.ask("GET", PEOPLE).status_code == 403
    staff = {"firstName": "A", "lastName": "B", "email": "a@example.com", "roles": ["operator"]}
    assert dev.ask("POST", PEOPLE, staff).status_code == 400
    me = next(person for person in dev.get(PEOPLE)["people"] if person["email"] == "dev@example.com")
    assert "operator" in me["roles"]
    refused = dev.ask("PUT", f"{PEOPLE}/{me['userId']}", {"roles": ["builder"], "isActive": True})
    assert refused.json()["code"] == "last_admin"


def _mails_to(address: str) -> int:
    return http.get("http://localhost:8025/api/v1/search", params={"query": f"to:{address}"}).json()["messages_count"]
