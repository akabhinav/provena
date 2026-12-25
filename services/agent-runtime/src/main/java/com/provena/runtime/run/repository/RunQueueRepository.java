package com.provena.runtime.run.repository;

import com.provena.runtime.run.model.QueuedRun;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The queue of runs. Workers read it for all tenants, so it never holds anything but IDs. */
@Repository
public class RunQueueRepository {

  private final JdbcClient jdbc;

  public RunQueueRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** A trial waits until no real work of its company waits any more. */
  public void add(UUID tenantId, UUID runId, UUID agentId, boolean isTrial) {
    jdbc.sql(
            """
            insert into run_queue (tenant_id, run_id, agent_id, is_trial)
            values (:tenantId, :runId, :agentId, :isTrial)
            """)
        .param("isTrial", isTrial)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .param("agentId", agentId)
        .update();
  }

  /** For the runs of team members, which their master starts directly. */
  public void addActive(UUID tenantId, UUID runId, UUID agentId) {
    jdbc.sql(
            """
            insert into run_queue (tenant_id, run_id, agent_id, started_at)
            values (:tenantId, :runId, :agentId, now())
            on conflict do nothing
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .param("agentId", agentId)
        .update();
  }

  public int countWaiting(UUID tenantId) {
    return jdbc.sql(
            "select count(*) from run_queue where tenant_id = :tenantId and started_at is null")
        .param("tenantId", tenantId)
        .query(Integer.class)
        .single();
  }

  /**
   * Takes the oldest runs of every tenant, up to that tenant's own limit. Nobody waits for others.
   */
  public List<QueuedRun> findNext(int activePerTenant, int limit) {
    return jdbc.sql(
            """
            select next.tenant_id, next.run_id
            from (select distinct tenant_id from run_queue where started_at is null) tenant
            cross join lateral (
              select q.tenant_id, q.run_id, q.created_at, q.is_trial
              from run_queue q
              where q.tenant_id = tenant.tenant_id and q.started_at is null
              order by q.is_trial, q.created_at
              limit greatest(0, :activePerTenant - (
                select count(*) from run_queue a
                where a.tenant_id = tenant.tenant_id and a.started_at is not null))
            ) next
            order by row_number() over (partition by next.tenant_id order by next.is_trial, next.created_at)
            limit :limit
            """)
        .param("activePerTenant", activePerTenant)
        .param("limit", limit)
        .query(RunQueueRepository::toQueuedRun)
        .list();
  }

  public void markStarted(UUID runId) {
    jdbc.sql("update run_queue set started_at = now() where run_id = :runId and started_at is null")
        .param("runId", runId)
        .update();
  }

  public void remove(UUID runId) {
    jdbc.sql("delete from run_queue where run_id = :runId").param("runId", runId).update();
  }

  public List<QueuedRun> findAllOf(UUID tenantId, UUID agentId) {
    return jdbc.sql(
            "select tenant_id, run_id from run_queue where tenant_id = :tenantId and agent_id = :agentId")
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .query(RunQueueRepository::toQueuedRun)
        .list();
  }

  public List<QueuedRun> findActiveSince(Instant before, int limit) {
    return jdbc.sql(
            """
            select tenant_id, run_id from run_queue
            where started_at < :before
            order by random()
            limit :limit
            """)
        .param("before", Timestamp.from(before))
        .param("limit", limit)
        .query(RunQueueRepository::toQueuedRun)
        .list();
  }

  private static QueuedRun toQueuedRun(ResultSet row, int number) throws SQLException {
    return new QueuedRun(
        row.getObject("tenant_id", UUID.class), row.getObject("run_id", UUID.class));
  }
}
