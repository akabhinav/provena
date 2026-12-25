LEAVE = """# Leave policy

## Paid leave
Every employee gets 24 days of paid leave each year.

## Sick leave
Tell your manager before ten in the morning when you are sick.
"""
TRAVEL = "# Travel policy\n\nBook flights in economy class for trips under six hours.\n"


def test_a_question_finds_the_right_passage_with_its_headings(company, load):
    collection = company.create("policies")
    company.upload(collection, "leave.md", LEAVE)
    company.upload(collection, "travel.md", TRAVEL)
    load()

    best = company.search("How many days of paid leave each year?", ["policies"])[0]

    assert best["title"] == "leave.md"
    assert best["text"].startswith("Leave policy > Paid leave")
    assert "24 days" in best["text"]
    assert best["id"].endswith("-1")


def test_a_question_that_nothing_answers_gets_an_empty_list(company, load):
    company.upload(company.create("policies"), "leave.md", LEAVE)
    load()
    assert company.search("Which planet orbits closest to Betelgeuse?", ["policies"]) == []


def test_a_right_that_is_taken_away_is_gone_at_the_next_search(company, load):
    collection = company.create("salaries", readers=["hr"])
    source = company.upload(collection, "leave.md", LEAVE)["sources"][0]["sourceId"]
    load()
    question = ("paid leave days", ["salaries"])
    assert company.search(*question, "hr")
    assert company.search(*question, "builder") == []

    company.client.put(
        f"/v1/sources/{source}/readers",
        json={"readers": ["director"]},
        headers=company.headers("builder"),
    )
    assert company.search(*question, "hr") == []
    assert company.search(*question, "hr", "director")


def test_a_company_never_sees_the_documents_of_another(company, other_company, load):
    collection = company.create("policies")
    company.upload(collection, "leave.md", LEAVE)
    other_company.create("policies")
    load()

    assert other_company.search("paid leave days", ["policies"]) == []
    address = f"/v1/collections/{collection}"
    answer = other_company.client.get(address, headers=other_company.headers("admin"))
    assert answer.status_code == 404


def test_a_deleted_document_is_gone_at_once(company, load):
    source = company.upload(company.create("policies"), "leave.md", LEAVE)["sources"][0]
    load()
    address = f"/v1/sources/{source['sourceId']}"
    assert company.client.delete(address, headers=company.headers("builder")).status_code == 204
    assert company.search("paid leave days", ["policies"]) == []


def test_a_load_that_fails_its_search_test_does_not_go_live(company, load, model_gateway):
    collection = company.create("policies")
    leave = company.upload(collection, "leave.md", LEAVE)["sources"][0]
    load()
    company.client.post(
        f"/v1/collections/{collection}/tests",
        json={"question": "economy flights class trips", "sourceId": leave["sourceId"]},
        headers=company.headers("builder"),
    )
    for number in range(6):
        company.upload(collection, f"travel-{number}.md", TRAVEL + f"\nPart {number}")
    load()

    newest, before = company.read(collection)["snapshots"][:2]
    assert newest["status"] == "REFUSED"
    assert "did not find its document" in newest["problems"][0]
    assert before["isLive"]
    assert company.search("economy flights", ["policies"]) == []


def test_one_broken_file_does_not_stop_the_others(company, load):
    collection = company.create("policies")
    company.upload(collection, "broken.pdf", b"%PDF-1.7 this is no real file")
    company.upload(collection, "leave.md", LEAVE)
    load()
    problems = {
        source["title"]: source["problem"] for source in company.read(collection)["sources"]
    }
    assert problems == {"broken.pdf": "This file could not be read", "leave.md": None}
    assert company.search("paid leave days", ["policies"])


def test_an_unchanged_document_is_not_embedded_again(company, load, model_gateway):
    collection = company.create("policies")
    company.upload(collection, "leave.md", LEAVE)
    load()
    before = model_gateway["embedded"]
    address = f"/v1/collections/{collection}/load"
    company.client.post(address, headers=company.headers("builder"))
    load()
    assert model_gateway["embedded"] == before + 1  # Only the question "which model is this?"


def test_a_page_inside_our_network_is_never_loaded(company, load):
    collection = company.create("pages")
    for address in ("http://127.0.0.1:1/", "http://169.254.169.254/latest", "http://[::1]/"):
        company.client.post(
            f"/v1/collections/{collection}/pages",
            json={"address": address},
            headers=company.headers("builder"),
        )
    load()
    problems = {source["problem"] for source in company.read(collection)["sources"]}
    assert problems == {"This address is inside a private network"}


def test_samples_for_test_cases_follow_the_rights_too(company, load):
    collection = company.create("bonuses", readers=["hr"])
    company.upload(
        collection, "bonus.md", "# Bonus\n\nEverybody gets a bonus of 500 INR in December."
    )
    load()
    question = {"collection": "bonuses", "count": 3}

    def pick(*roles: str) -> list[dict]:
        headers = company.headers(*roles)
        answer = company.client.post("/internal/samples", json=question, headers=headers)
        return answer.json()["passages"]

    assert "500 INR" in pick("hr")[0]["text"]
    assert pick("builder") == []
