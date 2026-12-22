"""Decides how a document is cut into passages. No database and no network here."""

import re
from dataclasses import dataclass
from pathlib import PurePath

from knowledge.platform.errors import invalid

LONGEST_PASSAGE = 1200
SHORTEST_PASSAGE = 200
KNOWN_FILES = {".md": "md", ".txt": "txt", ".html": "html", ".htm": "html"} | {
    ".pdf": "pdf",
    ".docx": "docx",
}


@dataclass(frozen=True)
class Block:
    """A paragraph, with the headings above it."""

    heading: str
    text: str


@dataclass(frozen=True)
class CutPassage:
    """A piece of a document that is long enough to make sense and short enough to be exact."""

    heading: str
    body: str

    def text_to_embed(self) -> str:
        """The headings belong to the meaning: "14 days" alone says nothing."""
        return f"{self.heading}\n{self.body}".strip()


def kind_of_file(name: str) -> str:
    """Knows a file by its ending."""
    kind = KNOWN_FILES.get(PurePath(name).suffix.lower())
    if kind is None:
        raise invalid("Please use a file of the kind " + ", ".join(sorted(KNOWN_FILES)))
    return kind


def cut(blocks: list[Block]) -> list[CutPassage]:
    """Joins short paragraphs under one heading, and splits long ones between sentences."""
    passages: list[CutPassage] = []
    for block in blocks:
        for piece in _pieces(block.text):
            last = passages[-1] if passages else None
            if last and _belong_together(last, block.heading, piece):
                passages[-1] = CutPassage(last.heading, f"{last.body}\n{piece}")
            else:
                passages.append(CutPassage(block.heading, piece))
    return passages


def _belong_together(last: CutPassage, heading: str, piece: str) -> bool:
    is_short = len(last.body) < SHORTEST_PASSAGE or len(piece) < SHORTEST_PASSAGE
    return (
        last.heading == heading and is_short and len(last.body) + len(piece) + 1 <= LONGEST_PASSAGE
    )


def _pieces(text: str) -> list[str]:
    clean = re.sub(r"[ \t\u00a0]+", " ", text).replace("\x00", "").strip()
    if len(clean) <= LONGEST_PASSAGE:
        return [clean] if clean else []
    pieces = [""]
    for sentence in re.split(r"(?<=[.!?\n])\s+", clean):
        for part in _hard_parts(sentence):
            if len(pieces[-1]) + len(part) + 1 > LONGEST_PASSAGE:
                pieces.append(part)
            else:
                pieces[-1] = f"{pieces[-1]} {part}".strip()
    return [piece for piece in pieces if piece]


def _hard_parts(sentence: str) -> list[str]:
    """A sentence without an end, such as a long table row, is split by length."""
    return [
        sentence[start : start + LONGEST_PASSAGE]
        for start in range(0, len(sentence), LONGEST_PASSAGE)
    ]
