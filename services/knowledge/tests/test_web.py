"""How a single page is fetched."""

import socket
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer
from types import SimpleNamespace

from knowledge.loading import web


class OnePage(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        self.send_response(200)
        self.send_header("Content-Type", "text/html")
        self.end_headers()
        self.wfile.write(b"<p>Hello</p>")

    def log_message(self, *_: object) -> None:
        """Keeps the output of the tests clean."""


def test_a_host_with_two_numbers_is_found_when_only_the_second_answers(monkeypatch):
    server = HTTPServer(("127.0.0.1", 0), OnePage)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    port = server.server_port
    kind = socket.SOCK_STREAM
    numbers = [(socket.AF_INET, kind, 6, "", (ip, port)) for ip in ("127.0.0.2", "127.0.0.1")]
    monkeypatch.setattr(web.socket, "getaddrinfo", lambda *_, **__: numbers)
    monkeypatch.setattr(web, "settings", lambda: SimpleNamespace(trusted_hosts="twice.example"))
    try:
        assert web.fetch(f"http://twice.example:{port}/").content == b"<p>Hello</p>"
    finally:
        server.shutdown()
