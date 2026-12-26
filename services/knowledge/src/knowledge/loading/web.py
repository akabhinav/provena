"""Loads a web page, and never an address inside our own network."""

import ipaddress
import socket
from dataclasses import dataclass
from urllib.parse import urljoin, urlsplit, urlunsplit

import httpx

from knowledge.platform.settings import settings

USER_AGENT = "knowledge-loader"
LARGEST_PAGE = 5 * 1024 * 1024
MOST_REDIRECTS = 5
TIMEOUT_SECONDS = 20


class PageError(Exception):
    """The page could not be loaded. The message is for a person."""

    def __init__(self, message: str, *, is_gone: bool = False) -> None:
        super().__init__(message)
        self.is_gone = is_gone


@dataclass(frozen=True)
class Page:
    """What came back, and from which address after all redirects."""

    address: str
    content: bytes
    content_type: str

    @property
    def is_html(self) -> bool:
        """Some servers forget to say what they send."""
        return self.content_type in ("text/html", "application/xhtml+xml", "")

    @property
    def is_readable(self) -> bool:
        """Pictures and programs have no text for us."""
        return self.is_html or self.content_type == "application/pdf"


def fetch(address: str) -> Page:
    """Follows redirects by hand, because each new address must pass the same check."""
    with httpx.Client(timeout=TIMEOUT_SECONDS, trust_env=False) as client:
        for _ in range(MOST_REDIRECTS):
            try:
                answer = _load_once(client, address)
            except (httpx.HTTPError, OSError, ValueError) as error:
                raise PageError("The page does not answer") from error
            if isinstance(answer, Page):
                return answer
            address = answer
    raise PageError("The page redirects too many times")


def _load_once(client: httpx.Client, address: str) -> Page | str:
    """The page, or the next address."""
    parts = urlsplit(address)
    if parts.scheme not in ("http", "https") or not parts.hostname:
        raise PageError("This is not a web address")
    port = parts.port or (443 if parts.scheme == "https" else 80)
    for number in _checked_numbers(parts.hostname, port):
        try:
            return _ask(client, address, number)
        except (httpx.ConnectError, httpx.ConnectTimeout):
            continue  # Many hosts have two numbers, and only one of them answers.
    raise PageError("The page does not answer")


def _ask(client: httpx.Client, address: str, number: str) -> Page | str:
    parts = urlsplit(address)
    port = parts.port or (443 if parts.scheme == "https" else 80)
    # We connect to the very number that we checked. The name could point elsewhere a moment later.
    host = f"[{number}]" if ":" in number else number
    target = urlunsplit((parts.scheme, f"{host}:{port}", parts.path or "/", parts.query, ""))
    headers = {"Host": parts.netloc.rpartition("@")[2], "User-Agent": USER_AGENT}
    extensions = {"sni_hostname": parts.hostname}
    with client.stream("GET", target, headers=headers, extensions=extensions) as response:
        if response.is_redirect:
            return urljoin(address, response.headers["location"])
        if response.is_error:
            status = response.status_code
            raise PageError(
                f"The page answered with the error {status}", is_gone=status in (404, 410)
            )
        kind = response.headers.get("content-type", "").partition(";")[0].strip().lower()
        return Page(address, _read_some(response), kind)


def _checked_numbers(host: str, port: int) -> list[str]:
    numbers = [
        str(found[4][0]) for found in socket.getaddrinfo(host, port, type=socket.SOCK_STREAM)
    ]
    trusted = {name.strip() for name in settings().trusted_hosts.split(",") if name.strip()}
    if host not in trusted and not all(ipaddress.ip_address(n).is_global for n in numbers):
        raise PageError("This address is inside a private network")
    return list(dict.fromkeys(numbers))


def _read_some(response: httpx.Response) -> bytes:
    content = bytearray()
    for chunk in response.iter_bytes():
        content.extend(chunk)
        if len(content) > LARGEST_PAGE:
            raise PageError("The page is larger than 5 MB")
    return bytes(content)
