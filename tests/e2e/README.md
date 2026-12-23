# Tests of the whole platform

**What does it do?** It uses the running platform from the outside, as people and other apps do, and checks the promises:
one payment for one invoice, no leak between companies, and runs that go on after a crash. `test_domains.py` gives real
work to the example agents of all ten domains, and `test_large_order.py`
carries one order through 17 agents that talk to each other.

**How do I run it?** `make first-run` once, then `make test-whole`. The crash tests stop and start services of
`tools/local.py`, so they do not work with `make up`.

**Where do I start reading?** `test_payments.py`.

**What does it depend on?** The simulators, which can be told to fail.

**What do I do when it breaks?** The message of a failed check holds the whole run. Open it in the studio by its ID.
