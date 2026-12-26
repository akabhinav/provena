"""Decides which pages belong to a website. No database and no network here."""

import re
from dataclasses import dataclass
from urllib.parse import parse_qsl, urlencode, urljoin, urlsplit, urlunsplit

LONGEST_ADDRESS = 2000
# These say where a visitor came from. The page is the same without them.
TRACKING = re.compile(r"^(utm_\w+|fbclid|gclid|mc_[ce]id)$")
NO_PAGES = re.compile(
    r"\.(avif|css|csv|docx?|eot|exe|gif|gz|ico|jpe?g|js|json|mov|mp[34]|png|pptx?|rss|svg|tar"
    r"|ttf|wav|web[mp]|woff2?|xlsx?|xml|zip)$",
    re.IGNORECASE,
)
SITEMAP_ENTRY = re.compile(r"<loc>\s*([^<\s]+)\s*</loc>")


@dataclass(frozen=True)
class Area:
    """The part of a website that a person asked for: one host, and everything below a folder."""

    host: str
    folder: str

    @classmethod
    def of(cls, address: str) -> "Area":
        """The folder of https://example.com/help/start.html is /help/."""
        parts = urlsplit(address)
        folder = parts.path or "/"
        if "." in folder.rpartition("/")[2]:
            folder = folder.rpartition("/")[0] + "/"
        return cls(parts.netloc.lower(), folder.rstrip("/"))

    def holds(self, address: str) -> bool:
        """True if this page belongs to the part."""
        parts = urlsplit(address)
        path = parts.path or "/"
        is_below = path == self.folder or path.startswith(self.folder + "/")
        return parts.netloc.lower() == self.host and is_below and not NO_PAGES.search(path)


def clean(address: str, base: str = "") -> str | None:
    """One way to write each address, so that no page is read twice."""
    try:
        parts = urlsplit(urljoin(base, address.strip()))
        query = [pair for pair in parse_qsl(parts.query) if not TRACKING.match(pair[0])]
    except ValueError:
        return None
    if parts.scheme not in ("http", "https") or not parts.netloc:
        return None
    whole = urlunsplit(
        (parts.scheme, parts.netloc.lower(), parts.path or "/", urlencode(query), "")
    )
    return whole if len(whole) <= LONGEST_ADDRESS else None


def addresses_in_sitemap(content: bytes) -> list[str]:
    """Reads only the addresses. A real XML reader would trust the file too much."""
    text = content.decode("utf-8", errors="replace")
    return [found.replace("&amp;", "&") for found in SITEMAP_ENTRY.findall(text)]
