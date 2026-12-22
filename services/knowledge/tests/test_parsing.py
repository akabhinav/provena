from io import BytesIO

import docx

from knowledge.loading.parsing import parse, read_html
from knowledge.loading.rules import LONGEST_PASSAGE, Block, cut


def test_a_page_is_read_without_its_menu_and_scripts():
    page = b"""<nav>Home</nav><h1>Leave</h1><p>24 days.</p><script>steal()</script>
      <h2>Sick</h2><ul><li>Call <p>us</p></li></ul>"""
    assert list(read_html(page)) == [Block("Leave", "24 days."), Block("Leave > Sick", "Call us")]


def test_a_word_file_keeps_its_headings_and_tables():
    document = docx.Document()
    document.add_heading("Limits", 1)
    document.add_paragraph("Ask first.")
    table = document.add_table(rows=1, cols=2)
    table.rows[0].cells[0].text, table.rows[0].cells[1].text = "Hotel", "5000"
    file = BytesIO()
    document.save(file)
    assert parse("docx", file.getvalue()) == [
        Block("Limits", "Ask first."),
        Block("Limits", "Hotel | 5000"),
    ]


def test_long_text_is_split_between_sentences_and_nothing_is_lost():
    text = " ".join(f"This is sentence number {number}." for number in range(300))
    passages = cut([Block("A", text)])
    assert all(len(passage.body) <= LONGEST_PASSAGE for passage in passages)
    assert " ".join(passage.body for passage in passages) == text


def test_short_paragraphs_join_only_under_the_same_heading():
    passages = cut([Block("A", "one"), Block("A", "two"), Block("B", "three")])
    assert [passage.body for passage in passages] == ["one\ntwo", "three"]
