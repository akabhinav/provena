"""Loads a web page, and never an address inside our own network."""

import ipaddress
import socket
from urllib.parse import urljoin, urlsplit, urlunsplit

import httpx

from knowledge.platform.settings import settings

LARGEST_PAGE = 5 * 1024 * 1024
MOST_REDIRECTS = 5
TIMEOUT_SECONDS = 20


class PageError(Exception):
    """The page could not be loaded. The message is for a person."""


def load_page(address: str) -> bytes:
    """Follows redirects by hand, because each new address must pass the same check."""
    with httpx.Client(timeout=TIMEOUT_SECONDS, trust_env=False) as client:
        for _ in range(MOST_REDIRECTS):
            try:
                content, next_address = _load_once(client, address)
            except (httpx.HTTPError, OSError, ValueError) as error:
                raise PageError("The page does not answer") from error
            if next_address is None:
                return content
            address = next_address
    raise PageError("The page redirects too many times")


def _load_once(client: httpx.Client, address: str) -> tuple[bytes, str | None]:
    parts = urlsplit(address)
    if parts.scheme not in ("http", "https") or not parts.hostname:
        raise PageError("This is not a web address")
    port = parts.port or (443 if parts.scheme == "https" else 80)
    number = _checked_number(parts.hostname, port)
    # We connect to the very number that we checked. The name could point elsewhere a moment later.
    host = f"[{number}]" if ":" in number else number
    target = urlunsplit((parts.scheme, f"{host}:{port}", parts.path or "/", parts.query, ""))
    headers = {"Host": parts.netloc.rpartition("@")[2], "User-Agent": "knowledge-loader"}
    extensions = {"sni_hostname": parts.hostname}
    with client.stream("GET", target, headers=headers, extensions=extensions) as response:
        if response.is_redirect:
            return b"", urljoin(address, response.headers["location"])
        if response.is_error:
            raise PageError(f"The page answered with the error {response.status_code}")
        return _read_some(response), None


def _checked_number(host: str, port: int) -> str:
    numbers = [
        str(found[4][0]) for found in socket.getaddrinfo(host, port, type=socket.SOCK_STREAM)
    ]
    trusted = {name.strip() for name in settings().trusted_hosts.split(",") if name.strip()}
    if host not in trusted and not all(ipaddress.ip_address(n).is_global for n in numbers):
        raise PageError("This address is inside a private network")
    return numbers[0]


def _read_some(response: httpx.Response) -> bytes:
    content = bytearray()
    for chunk in response.iter_bytes():
        content.extend(chunk)
        if len(content) > LARGEST_PAGE:
            raise PageError("The page is larger than 5 MB")
    return bytes(content)
