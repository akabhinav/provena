"""Reads the text of a file. A broken or hostile file can only hurt its own small process."""

import json
import resource
import subprocess
import sys
from collections.abc import Callable, Iterator
from io import BytesIO

from knowledge.loading.rules import Block

LONGEST_SECONDS = 60
MOST_MEMORY = 1024 * 1024 * 1024
HEADINGS = {f"h{level}": level for level in range(1, 7)}
WITHOUT_TEXT = ["script", "style", "noscript", "nav", "footer", "header", "aside", "template"]


class UnreadableFileError(Exception):
    """The file has no text that we can read."""


def parse(kind: str, content: bytes) -> list[Block]:
    """Reads a file in a process of its own, with little memory and little time."""
    command = [sys.executable, "-m", "knowledge.loading.parsing", kind]
    try:
        done = subprocess.run(  # noqa: S603
            command,
            input=content,
            capture_output=True,
            timeout=LONGEST_SECONDS,
            check=True,
            # The process gets no secrets: it needs none, and the file may be hostile.
            env={"PATH": "/usr/bin:/bin"},
        )
        blocks = [Block(*pair) for pair in json.loads(done.stdout)]
    except (subprocess.SubprocessError, ValueError) as error:
        raise UnreadableFileError("This file could not be read") from error
    if not blocks:
        raise UnreadableFileError("This file has no text. Scanned pages are not supported yet")
    return blocks


def read_markdown(content: bytes) -> Iterator[Block]:
    """Markdown keeps its headings as lines that start with #."""
    path = HeadingPath()
    paragraph: list[str] = []
    in_code = False
    for line in _decode(content).splitlines():
        if line.startswith("```"):
            in_code = not in_code
        level = len(line) - len(line.lstrip("#"))
        is_heading = not in_code and 1 <= level <= 6 and line[level : level + 1] == " "
        if (is_heading or not line.strip()) and paragraph:
            yield Block(path.text(), "\n".join(paragraph))
            paragraph = []
        if is_heading:
            path.add(level, line[level:].strip())
        elif line.strip():
            paragraph.append(line)
    if paragraph:
        yield Block(path.text(), "\n".join(paragraph))


def read_text(content: bytes) -> Iterator[Block]:
    """Plain text has only paragraphs."""
    for paragraph in _decode(content).split("\n\n"):
        yield Block("", paragraph.strip())


def read_html(content: bytes) -> Iterator[Block]:
    """Reads what a person would read on a page, without menus and scripts."""
    from bs4 import BeautifulSoup

    page = BeautifulSoup(content, "html.parser")
    for tag in page(WITHOUT_TEXT):
        tag.decompose()
    path = HeadingPath()
    for tag in page.find_all([*HEADINGS, "p", "li", "pre", "tr", "blockquote", "dd"]):
        text = tag.get_text(" ", strip=True)
        if tag.name in HEADINGS:
            path.add(HEADINGS[tag.name], text)
        # The text of an inner tag is already part of the outer one.
        elif text and tag.find_parent(["li", "tr", "blockquote", "dd"]) is None:
            yield Block(path.text(), text)


def read_pdf(content: bytes) -> Iterator[Block]:
    """A PDF has no reliable headings, so the page number takes their place."""
    from pypdf import PdfReader

    for number, page in enumerate(PdfReader(BytesIO(content)).pages, start=1):
        for paragraph in page.extract_text().split("\n\n"):
            if paragraph.strip():
                yield Block(f"Page {number}", paragraph.strip())


def read_docx(content: bytes) -> Iterator[Block]:
    """Word files keep their headings as styles."""
    from docx import Document
    from docx.table import Table

    path = HeadingPath()
    for part in Document(BytesIO(content)).iter_inner_content():
        if isinstance(part, Table):
            for row in part.rows:
                yield Block(path.text(), " | ".join(cell.text.strip() for cell in row.cells))
            continue
        style = part.style.name if part.style else ""
        if style.startswith("Heading ") and style[8:].isdigit():
            path.add(int(style[8:]), part.text.strip())
        elif part.text.strip():
            yield Block(path.text(), part.text.strip())


class HeadingPath:
    """The headings above the current place, such as "Leave > Sick leave"."""

    def __init__(self) -> None:
        self._headings: list[tuple[int, str]] = []

    def add(self, level: int, text: str) -> None:
        """A new heading ends all headings of its own level and below."""
        self._headings = [pair for pair in self._headings if pair[0] < level]
        self._headings.append((level, text))

    def text(self) -> str:
        """The whole path as one line."""
        return " > ".join(text for _, text in self._headings)


READERS: dict[str, Callable[[bytes], Iterator[Block]]] = {
    "md": read_markdown,
    "txt": read_text,
    "html": read_html,
    "pdf": read_pdf,
    "docx": read_docx,
}


def _decode(content: bytes) -> str:
    return content.decode("utf-8-sig", errors="replace")


def _main() -> None:
    resource.setrlimit(resource.RLIMIT_AS, (MOST_MEMORY, MOST_MEMORY))
    resource.setrlimit(resource.RLIMIT_CPU, (LONGEST_SECONDS, LONGEST_SECONDS))
    blocks = READERS[sys.argv[1]](sys.stdin.buffer.read())
    json.dump([[block.heading, block.text] for block in blocks if block.text], sys.stdout)


if __name__ == "__main__":
    _main()
