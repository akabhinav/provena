# Knowledge service

**What does it do?** It loads the documents of a company, cuts them into passages, and finds the ones that answer a
question and that the person may read. It also has the AI judge that scores answers in tests.

**How do I run it?** `make infra build start`, then `python3 tools/local.py restart knowledge` after a change. Port 8084.

**Where do I start reading?** `search/service.py` for a search, and `loading/service.py` for a load. `loading/rules.py`
shows how a text is cut.

**What does it depend on?** PostgreSQL with pgvector (schema `knowledge`), and the model gateway for embeddings and judging.

**What do I do when it breaks?** A load that failed says why in the studio, and the documents from before stay in use. If
good questions find nothing, look at `LOWEST_LIKENESS`, because each embedding model has its own scale.
