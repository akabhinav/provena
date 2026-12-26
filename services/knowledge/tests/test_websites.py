"""Whole websites: which pages belong to them, and how they stay up to date."""

import pytest

from knowledge.loading.web import Page, PageError
from knowledge.website.rules import Area, clean

HOME = "https://www.example.com/help/"


@pytest.mark.parametrize(
    ("start", "address", "is_inside"),
    [
        ("https://a.com", "https://a.com/x", True),
        ("https://a.com/help", "https://a.com/help/pay?page=2", True),
        ("https://a.com/help/start.html", "https://a.com/help/pay", True),
        ("https://a.com/help", "https://a.com/helpers", False),
        ("https://a.com/help", "https://a.com/jobs", False),
        ("https://a.com", "https://b.a.com/x", False),
        ("https://a.com", "https://a.com/logo.PNG", False),
    ],
)
def test_only_pages_below_the_address_belong_to_it(start, address, is_inside):
    assert Area.of(start).holds(address) == is_inside


@pytest.mark.parametrize(
    ("written", "expected"),
    [
        ("pay#fees", HOME + "pay"),
        ("../jobs?utm_source=x&id=7", "https://www.example.com/jobs?id=7"),
        ("mailto:hello@example.com", None),
        ("javascript:void(0)", None),
    ],
)
def test_an_address_has_only_one_way_to_be_written(written, expected):
    assert clean(written, HOME) == expected


class Site:
    """A website in memory. Its pages can change, break or go away."""

    def __init__(self) -> None:
        self.asked: list[str] = []
        self.pages = {
            "/robots.txt": "User-agent: *\nDisallow: /help/secret\nCrawl-delay: 0",
            "/sitemap.xml": "<url><loc>https://www.example.com/help/hidden</loc></url>",
            "/help/": self.page("Help", '<a href="pay">Pay</a> <a href="/help/leave?utm_id=1">L</a>'
                                '<a href="/jobs">Jobs</a> <a href="secret">S</a>'),
            "/help/pay": self.page("Pay", "<p>Salaries arrive on the last working day.</p>"),
            "/help/leave": self.page("Leave", "<p>Everybody gets 24 days of paid leave.</p>"
                                     '<a href="/help/">Home</a>'),
            "/help/hidden": self.page("Hidden", "<p>Umbrellas are behind the door.</p>"),
            "/help/secret": self.page("Secret", "<p>Not for programs.</p>"),
            "/jobs": self.page("Jobs", "<p>We look for a pilot.</p>"),
        }  # fmt: skip

    @staticmethod
    def page(title: str, body: str) -> str:
        text = f"<h1>{title}</h1>{body}<p>About {title}.</p>"
        return f"<html><title>{title}</title><nav>{body}</nav>{text}</html>"

    def fetch(self, address: str) -> Page:
        self.asked.append(address)
        address = address.replace("https://example.com", "https://www.example.com")
        found = self.pages.get(address.removeprefix("https://www.example.com"))
        if found is None:
            raise PageError("The page answered with the error 404", is_gone=True)
        if isinstance(found, PageError):
            raise found
        return Page(address, found.encode(), "text/html")


@pytest.fixture
def site(monkeypatch):
    from knowledge.loading import service
    from knowledge.website import crawler

    made = Site()
    monkeypatch.setattr(crawler, "fetch", made.fetch)
    monkeypatch.setattr(service, "fetch", made.fetch)
    monkeypatch.setattr(crawler, "PAUSE_SECONDS", 0)
    return made


def add(company, collection: str, **more) -> dict:
    answer = company.client.post(
        f"/v1/collections/{collection}/websites",
        json={"address": "https://example.com/help/"} | more,
        headers=company.headers("builder"),
    )
    assert answer.status_code == 201, answer.text
    return answer.json()["websites"][0]


def titles(company, collection: str) -> list[str]:
    return [source["title"] for source in company.read(collection)["sources"]]


def load_again(company, collection: str) -> None:
    company.client.post(f"/v1/collections/{collection}/load", headers=company.headers("builder"))


def test_all_pages_come_in_but_none_that_the_site_forbids(company, load, site):
    collection = company.create("help")
    add(company, collection)
    load()

    assert titles(company, collection) == ["Help", "Hidden", "Leave", "Pay"]
    assert "last working day" in company.search("When do salaries arrive?", ["help"])[0]["text"]
    view = company.read(collection)["websites"][0]
    assert view["pages"] == 4 and view["problem"] is None
    assert len(site.asked) == len(set(site.asked)), "no page is asked for twice in one load"


def test_pages_follow_the_website(company, load, site, model_gateway):
    collection = company.create("help")
    add(company, collection)
    load()
    del site.pages["/help/pay"]
    site.pages["/help/leave"] = site.page("Leave", "<p>Everybody gets 30 days of paid leave.</p>")
    site.pages["/help/hidden"] = PageError("The page answered with the error 503")
    before = model_gateway["embedded"]
    load_again(company, collection)
    load()

    assert model_gateway["embedded"] - before <= 3, "unchanged pages are not embedded again"
    assert titles(company, collection) == ["Help", "Hidden", "Leave"], "a silent page stays"
    assert "30 days" in company.search("How many days of paid leave?", ["help"])[0]["text"]
    assert company.search("When do salaries arrive?", ["help"]) == []
    assert company.search("Where are the umbrellas behind the door?", ["help"])


def test_a_website_that_is_down_loses_nothing(company, load, site):
    collection = company.create("help")
    add(company, collection)
    load()
    site.pages = {}
    load_again(company, collection)
    load()

    assert len(titles(company, collection)) == 4
    assert "404" in company.read(collection)["websites"][0]["problem"]
    assert company.search("When do salaries arrive?", ["help"])


def test_a_large_website_ends_at_its_limit_and_says_so(company, load, site):
    collection = company.create("help")
    add(company, collection, mostPages=2)
    load()
    assert len(titles(company, collection)) == 2
    assert "more than 2 pages" in company.read(collection)["websites"][0]["problem"]


def test_a_removed_website_takes_its_pages_along(company, load, site):
    collection = company.create("help")
    website = add(company, collection)
    load()
    address = f"/v1/websites/{website['websiteId']}"
    assert company.client.delete(address, headers=company.headers("viewer")).status_code == 403
    assert company.client.delete(address, headers=company.headers("builder")).status_code == 204
    assert titles(company, collection) == []


def test_a_collection_loads_itself_when_its_day_comes(company, load, site):
    from knowledge.platform.database import queue_transaction

    collection = company.create("help")
    add(company, collection)
    load()

    def change(plan: dict):
        address = f"/v1/collections/{collection}/plan"
        return company.client.put(address, json=plan, headers=company.headers("builder"))

    assert change({"days": 2}).status_code >= 400
    view = change({"days": 7}).json()
    assert view["plan"]["days"] == 7
    asked = len(site.asked)
    load()
    assert len(site.asked) == asked, "a week has not passed"

    with queue_transaction() as connection:
        connection.execute(
            "update load_plan set next_at = now() where collection_id = %s", [collection]
        )
    load()
    assert len(site.asked) > asked
