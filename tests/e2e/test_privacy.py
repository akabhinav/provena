"""A company decides how long runs are kept, and erases one person when asked."""

from uuid import uuid4

from people import RUNTIME, STUDIO, Person, http, run_agent, wait_for, wait_for_run

KEEPING = f"{RUNTIME}/v1/privacy/keeping"
ERASURES = f"{RUNTIME}/v1/privacy/erasures"
PEOPLE = f"{STUDIO}/v1/company/people"
SIGN_IN = "http://localhost:8180"


def test_everything_of_one_person_is_erased(asha, dev, agents):
    guest, user_id = _new_colleague(dev)
    run_id = run_agent(guest, agents["policy-assistant"], "How many days of leave do I have?")
    wait_for_run(guest, run_id)
    other_run = run_agent(asha, agents["policy-assistant"], "How many days of leave do I have?")
    wait_for_run(asha, other_run)

    assert asha.ask("POST", ERASURES, {"userId": user_id}).status_code == 403
    assert dev.ask("POST", ERASURES, {"userId": user_id}).status_code == 202
    done = wait_for(lambda: [one for one in dev.get(ERASURES) if one["userId"] == user_id and one["finishedAt"]])[0]
    assert done["runs"] == 1
    assert dev.ask("GET", f"{RUNTIME}/v1/runs/{run_id}").status_code == 404
    assert dev.ask("GET", f"{RUNTIME}/v1/runs/{other_run}").status_code == 200

    assert dev.ask("DELETE", f"{PEOPLE}/{user_id}").status_code == 204
    assert user_id not in [person["userId"] for person in dev.get(PEOPLE)["people"]]
    assert user_id not in [person["userId"] for person in dev.get(f"{STUDIO}/v1/people")]


def test_nobody_erases_themselves(lena):
    user_id = lena.get(f"{STUDIO}/v1/me")["userId"]
    assert lena.ask("POST", ERASURES, {"userId": user_id}).json()["code"] == "erase_self"
    assert lena.ask("DELETE", f"{PEOPLE}/{user_id}").json()["code"] == "last_admin"


def test_the_time_that_runs_are_kept(asha, lena):
    assert asha.ask("PUT", KEEPING, {"keepDays": 30}).status_code == 403
    assert lena.ask("PUT", KEEPING, {"keepDays": 1}).status_code == 400
    assert lena.put(KEEPING, {"keepDays": 3650})["keepDays"] == 3650
    assert lena.put(KEEPING, {"keepDays": None})["keepDays"] is None


def _new_colleague(dev: Person) -> tuple[Person, str]:
    """Invites somebody, and chooses the password as this person would."""
    email = f"guest.{uuid4().hex[:6]}@example.com"
    user_id = dev.post(PEOPLE, {"firstName": "Guest", "lastName": "G", "email": email, "roles": []})["userId"]
    keys = {"grant_type": "password", "client_id": "admin-cli", "username": "admin", "password": "admin"}
    token = http.post(f"{SIGN_IN}/realms/master/protocol/openid-connect/token", data=keys).json()["access_token"]
    answer = http.put(
        f"{SIGN_IN}/admin/realms/provena/users/{user_id}/reset-password",
        json={"type": "password", "value": "provena", "temporary": False},
        headers={"Authorization": f"Bearer {token}"},
    )
    answer.raise_for_status()
    return Person(email), user_id
