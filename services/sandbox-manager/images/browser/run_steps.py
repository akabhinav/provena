"""Performs browser steps from standard input and prints the visible text."""

import json
import os
import sys
from urllib.parse import urlsplit

from playwright.sync_api import Page, sync_playwright

LONGEST_STEP_MS = 20_000
LONGEST_TEXT = 20_000


def do_step(page: Page, step: dict) -> str | None:
    """Performs one step. Only reading gives text back."""
    if "open" in step:
        page.goto(step["open"], wait_until="domcontentloaded")
    elif "click" in step:
        page.get_by_text(step["click"], exact=False).first.click()
    elif "fill" in step:
        page.get_by_label(step["fill"]).first.fill(str(step.get("with", "")))
    elif "read" in step:
        return page.inner_text("body")[:LONGEST_TEXT]
    else:
        raise ValueError(f"This step is not known: {sorted(step)}")
    return None


def proxy() -> dict | None:
    """The only way out of the sandbox. Chromium wants the name and the password apart."""
    address = os.environ.get("HTTPS_PROXY")
    if not address:
        return None
    parts = urlsplit(address)
    return {
        "server": f"http://{parts.hostname}:{parts.port}",
        "username": parts.username or "",
        "password": parts.password or "",
    }


def main() -> None:
    steps = json.load(sys.stdin)["steps"]
    with sync_playwright() as playwright:
        # The container is the wall around the browser, so its inner sandbox is not needed.
        browser = playwright.chromium.launch(proxy=proxy(), args=["--no-sandbox"])
        page = browser.new_page()
        page.set_default_timeout(LONGEST_STEP_MS)
        texts = [text for step in steps if (text := do_step(page, step)) is not None]
        texts = texts or [page.inner_text("body")[:LONGEST_TEXT]]
        print(json.dumps({"address": page.url, "texts": texts}))
        browser.close()


if __name__ == "__main__":
    main()
