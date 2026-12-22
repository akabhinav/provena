# 4. The database keeps companies apart

**Decision.** All companies of a cell share tables. PostgreSQL row rules show each request only the rows of its company.
The services sign in as a user that does not own the tables, so the rules always apply.

**Why.** A forgotten `where` in our code then returns nothing, and not the data of somebody else. One database for each
company would be stronger, but a thousand of them are hard to change and to pay for.

**Cells.** A cell is a full copy of the platform for a group of companies. A problem stays inside its cell, and a company
with strict rules can have a cell of its own.
