"""Answers a search with passages that this person may read."""

from knowledge.platform.database import tenant_transaction
from knowledge.platform.model_gateway import embed
from knowledge.platform.security import Caller
from knowledge.platform.settings import settings
from knowledge.search import repository
from knowledge.search.models import Passage, SampleQuestion, SearchAnswer, SearchQuestion


def search(caller: Caller, question: SearchQuestion) -> SearchAnswer:
    """Finds passages. If nothing fits well enough, it says so instead of guessing."""
    model, [vector] = embed(caller, [question.query])
    with tenant_transaction(caller.tenant_id) as connection:
        versions = repository.find_readable_versions(connection, caller, question.collections)
        # During a change of the model, old vectors wait for their next load.
        ids = [version_id for version_id, row in versions.items() if row["model"] == model]
        found = repository.find_passages(
            connection,
            caller.tenant_id,
            ids,
            repository.Question(question.query, vector, question.limit),
        )
    lowest = settings().lowest_likeness
    return SearchAnswer(
        passages=[
            _passage(row, versions[row["version_id"]])
            for row in found
            if row["has_all"] or row["likeness"] >= lowest
        ]
    )


def pick_samples(caller: Caller, question: SampleQuestion) -> SearchAnswer:
    """Different passages each time, so that a second round brings new test cases."""
    with tenant_transaction(caller.tenant_id) as connection:
        versions = repository.find_readable_versions(connection, caller, [question.collection])
        found = repository.pick_passages(
            connection, caller.tenant_id, list(versions), question.count
        )
    return SearchAnswer(passages=[_passage(row, versions[row["version_id"]]) for row in found])


def _passage(row: dict, version: dict) -> Passage:
    heading = row["heading"]
    return Passage(
        id=f"{row['version_id'].hex[:8]}-{row['position']}",
        title=version["title"],
        link=version["link"],
        text=f"{heading}\n{row['body']}" if heading else row["body"],
        score=round(float(row["likeness"]), 4),
    )
