"""Opens the database for one company at a time."""

from collections.abc import Iterator
from contextlib import contextmanager
from functools import lru_cache
from pathlib import Path
from uuid import UUID

import psycopg
from pgvector.psycopg import register_vector
from psycopg.rows import DictRow, dict_row
from psycopg_pool import ConnectionPool

from knowledge.platform.settings import settings

Connection = psycopg.Connection[DictRow]
MIGRATIONS = Path(__file__).parents[3] / "migrations"
MIGRATION_LOCK = 731_904


@lru_cache
def pool() -> ConnectionPool[Connection]:
    """One pool for the whole service, as the user that row rules apply to."""
    chosen = settings()
    return ConnectionPool(
        chosen.database_address(chosen.db_app_user, chosen.db_app_password),
        kwargs={"row_factory": dict_row},
        configure=register_vector,
        min_size=1,
        max_size=chosen.db_pool_size,
        open=True,
    )


@contextmanager
def tenant_transaction(tenant_id: UUID) -> Iterator[Connection]:
    """A transaction that sees the rows of one company. Never call another service inside it."""
    with pool().connection() as connection:
        connection.execute("select set_config('app.tenant_id', %s, true)", [str(tenant_id)])
        yield connection


@contextmanager
def queue_transaction() -> Iterator[Connection]:
    """A transaction for the job table, which holds IDs only. It sees no company's rows."""
    with pool().connection() as connection:
        yield connection


def migrate() -> None:
    """Runs each new migration once, also when several copies of the service start together."""
    chosen = settings()
    address = chosen.database_address(chosen.db_owner_user, chosen.db_owner_password)
    with psycopg.connect(address) as connection:
        connection.execute("select pg_advisory_xact_lock(%s)", [MIGRATION_LOCK])
        connection.execute("create schema if not exists knowledge")
        connection.execute("create table if not exists migration (name text primary key)")
        done = {row[0] for row in connection.execute("select name from migration")}
        for file in sorted(MIGRATIONS.glob("*.sql")):
            if file.name not in done:
                connection.execute(file.read_bytes())
                connection.execute("insert into migration values (%s)", [file.name])
