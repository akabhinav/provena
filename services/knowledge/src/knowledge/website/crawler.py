"""Walks through a website from page to page, slowly and only where the site allows it."""

import tempfile
import time
from collections import deque
from collections.abc import Callable
from dataclasses import dataclass, field
from pathlib import Path
from urllib.parse import urljoin
from urllib.robotparser import RobotFileParser

from knowledge.loading.parsing import Links, read_links
from knowledge.loading.web import USER_AGENT, PageError, fetch
from knowledge.website.rules import Area, addresses_in_sitemap, clean

PAUSE_SECONDS = 0.2
LONGEST_PAUSE = 5.0
MOST_SITEMAPS = 20


@dataclass
class Found:
    """What a walk brought home. A page that is silent today is not gone."""

    titles: dict[str, str] = field(default_factory=dict)
    silent: set[str] = field(default_factory=set)
    is_cut: bool = False


class PageStore:
    """Keeps the pages of one walk on disk, so that no page is loaded twice in one load."""

    def __init__(self) -> None:
        self._folder = tempfile.TemporaryDirectory(prefix="website-")
        self._files: dict[str, Path] = {}

    def __enter__(self) -> "PageStore":
        return self

    def __exit__(self, *_: object) -> None:
        self._folder.cleanup()

    def add(self, address: str, content: bytes) -> None:
        """Keeps one page."""
        file = Path(self._folder.name) / str(len(self._files))
        file.write_bytes(content)
        self._files[address] = file

    def find(self, address: str) -> bytes | None:
        """Nothing, if the walk did not come by this page."""
        file = self._files.get(address)
        return file.read_bytes() if file else None


class Walk:
    """One walk through one website, the pages near the start first."""

    def __init__(self, start: str, most_pages: int, store: PageStore) -> None:
        self._start = clean(start) or start
        self._area = Area.of(self._start)
        self._most = most_pages
        self._store = store
        self._manners = _read_manners(self._start)
        self._pause = min(
            LONGEST_PAUSE, float(self._manners.crawl_delay(USER_AGENT) or PAUSE_SECONDS)
        )
        self._waiting: deque[str] = deque()
        self._seen: set[str] = set()
        self._found = Found()

    def run(self, still_working: Callable[[], None]) -> Found:
        """Raises a page error if the first page does not answer. Then nothing is known."""
        if not self._manners.can_fetch(USER_AGENT, self._start):
            raise PageError("The website does not want to be read by programs (robots.txt)")
        self._seen.add(self._start)
        self._visit(self._start, is_start=True)
        self._add_all(self._in_sitemaps())
        while self._waiting:
            if len(self._found.titles) >= self._most:
                self._found.is_cut = True
                break
            still_working()
            time.sleep(self._pause)
            self._visit(self._waiting.popleft())
        return self._found

    def _visit(self, address: str, *, is_start: bool = False) -> None:
        try:
            page = fetch(address)
        except PageError as error:
            if is_start:
                raise
            if not error.is_gone:
                self._found.silent.add(address)
            return
        final = clean(page.address) or address
        self._seen.add(final)
        if is_start:
            # The address example.com often leads to www.example.com, and all links go there.
            self._area = Area(Area.of(final).host, self._area.folder)
        is_ours = is_start or self._area.holds(final)
        if not is_ours or not page.is_readable or final in self._found.titles:
            return
        links = read_links(page.content) if page.is_html else Links(title="", addresses=[])
        self._store.add(final, page.content)
        self._found.titles[final] = links.title or final
        self._add_all(urljoin(final, link) for link in links.addresses)

    def _add_all(self, addresses) -> None:  # noqa: ANN001
        for address in addresses:
            one = clean(address)
            is_new = one is not None and one not in self._seen and self._area.holds(one)
            if is_new and self._manners.can_fetch(USER_AGENT, one):
                self._seen.add(one)
                self._waiting.append(one)

    def _in_sitemaps(self) -> list[str]:
        """Pages that no other page links to. A sitemap can name further sitemaps."""
        waiting = list(self._manners.site_maps() or [urljoin(self._start, "/sitemap.xml")])
        pages: list[str] = []
        for number in range(MOST_SITEMAPS):
            if number >= len(waiting):
                break
            named = addresses_in_sitemap(_content_of(waiting[number]))
            waiting += [address for address in named if address.endswith(".xml")]
            pages += [address for address in named if not address.endswith(".xml")]
        return pages


def _read_manners(start: str) -> RobotFileParser:
    manners = RobotFileParser()
    text = _content_of(urljoin(start, "/robots.txt")).decode("utf-8", errors="replace")
    manners.parse(text.splitlines())
    return manners


def _content_of(address: str) -> bytes:
    try:
        return fetch(address).content
    except PageError:
        return b""
