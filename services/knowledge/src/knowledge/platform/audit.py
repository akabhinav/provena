"""Writes down who changed what, and lets admins read it."""

from datetime import date
from typing import Annotated

from fastapi import APIRouter, Depends, Query
from psycopg.types.json import Jsonb

from knowledge.platform.database import Connection, tenant_transaction
from knowledge.platform.security import Caller, require_role

router = APIRouter()


def add_audit(connection: Connection, caller: Caller, action: str, subject: str) -> None:
    """Saved in the same transaction as the change itself."""
    connection.execute(
        """
        insert into audit_event (tenant_id, actor, action, subject, details)
        values (%s, %s, %s, %s, %s)
        """,
        [caller.tenant_id, caller.user_id, action, subject, Jsonb({})],
    )


@router.get("/v1/audit")
def read_audit(
    caller: Annotated[Caller, Depends(require_role("admin"))],
    first_day: Annotated[date, Query(alias="from")],
    last_day: Annotated[date, Query(alias="to")],
) -> list[dict]:
    """This service's part of the audit log."""
    with tenant_transaction(caller.tenant_id) as connection:
        rows = connection.execute(
            """
            select happened_at, actor, action, subject, details
            from audit_event
            where tenant_id = %s and happened_at >= %s and happened_at < %s::date + 1
            order by happened_at desc
            limit 5000
            """,
            [caller.tenant_id, first_day, last_day],
        ).fetchall()
    return [
        {
            "happenedAt": row["happened_at"],
            "actor": row["actor"],
            "action": row["action"],
            "subject": row["subject"],
            "details": row["details"],
        }
        for row in rows
    ]
