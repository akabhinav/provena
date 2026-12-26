# Knowledge

A collection holds documents that agents may search. Open **Knowledge**, make a collection, and add:

- **Files**: Markdown, text, HTML, PDF with real text, and Word, up to 25 MB each.
- **One web page.**
- **A whole website**, up to 1,000 pages.

## A whole website

Choose **Add from the web** and enter an address, such as `https://www.example.com/help`. Provena reads that page and then
everything below it: `/help/payments` belongs to it, `/jobs` does not. For the whole site, enter only its name.

- It follows links and the sitemap, also to PDF files. Pages near the start come first, and it stops at your limit and says so.
- It reads slowly, about five pages in a second at most, and keeps to the `robots.txt` of the site.
- It reads what the server sends. Pages that a browser builds with a script, and pages behind a login, stay empty.
- It never opens addresses inside your own network, unless an operator has allowed that host.

## Keeping it up to date

Choose **Load every day**, **week** or **30 days** at the top of a collection. Each load looks at everything again:

| What happened | What Provena does |
| --- | --- |
| A page is new | It comes in |
| The text of a page changed | Only that page is prepared again, so a load costs little |
| A page is gone (error 404 or 410) | It leaves every search. If a search test needs it, it stays and shows a problem |
| A page or the whole site does not answer | Nothing changes, and the problem is shown |

A load is all or nothing. Searches see the old picture until the new one is complete and has passed your **search tests**:
questions that must find a certain document. If one fails, the new load is not used, and the page says why.

## Who may read what

A collection, and each document in it, can be for certain roles only. An agent finds only what the person who asks may read.
Visitors of a website and people in WhatsApp have no role.

The code: `website` walks through sites, `loading` prepares the text, `search` finds it, all in `services/knowledge`.
