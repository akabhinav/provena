"""The list of collections that must be loaded. Several workers can share it."""

from dataclasses import dataclass
from uuid import UUID

from knowledge.platform.database import Connection

LEASE_MINUTES = 15


@dataclass(frozen=True)
class LoadJob:
    """One collection to load. The change number shows if somebody asked again meanwhile."""

    tenant_id: UUID
    collection_id: UUID
    change: int
    tries: int


def add(connection: Connection, tenant_id: UUID, collection_id: UUID) -> None:
    """Asks for a load. Ten uploads in a row lead to few loads, not ten."""
    connection.execute(
        """
        insert into load_job (tenant_id, collection_id) values (%s, %s)
        on conflict (tenant_id, collection_id)
        do update set change = default, tries = 0, run_after = now()
        """,
        [tenant_id, collection_id],
    )


def add_due(connection: Connection) -> None:
    """Turns every plan whose time has come into a job, and sets the time of the next one."""
    connection.execute(
        """
        with due as (
          update load_plan set next_at = now() + make_interval(days => days)
          where next_at <= now()
          returning tenant_id, collection_id)
        insert into load_job (tenant_id, collection_id)
        select tenant_id, collection_id from due
        on conflict (tenant_id, collection_id) do nothing
        """
    )


def hold(connection: Connection, job: LoadJob) -> None:
    """Says that this worker is still at it, so that no other one starts the same job."""
    connection.execute(
        """
        update load_job set run_after = now() + make_interval(mins => %s)
        where tenant_id = %s and collection_id = %s and change = %s
        """,
        [LEASE_MINUTES, job.tenant_id, job.collection_id, job.change],
    )


def take_next(connection: Connection) -> LoadJob | None:
    """Takes a job for a while. If this worker dies, another one finds the job again."""
    row = connection.execute(
        """
        update load_job set tries = tries + 1, run_after = now() + make_interval(mins => %s)
        where (tenant_id, collection_id) = (
          select tenant_id, collection_id from load_job
          where run_after <= now()
          order by run_after
          for update skip locked
          limit 1)
        returning tenant_id, collection_id, change, tries
        """,
        [LEASE_MINUTES],
    ).fetchone()
    return LoadJob(**row) if row else None


def finish(connection: Connection, job: LoadJob) -> None:
    """Removes the job, unless somebody asked for another load in the meantime."""
    connection.execute(
        "delete from load_job where tenant_id = %s and collection_id = %s and change = %s",
        [job.tenant_id, job.collection_id, job.change],
    )


def try_later(connection: Connection, job: LoadJob) -> None:
    """Waits longer after each failure, up to an hour."""
    connection.execute(
        """
        update load_job set run_after = now() + make_interval(secs => %s)
        where tenant_id = %s and collection_id = %s and change = %s
        """,
        [min(5 * 2**job.tries, 3600), job.tenant_id, job.collection_id, job.change],
    )
