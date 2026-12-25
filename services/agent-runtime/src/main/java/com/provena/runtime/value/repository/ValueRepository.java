package com.provena.runtime.value.repository;

import com.provena.runtime.value.model.WorkByHand;
import com.provena.runtime.value.model.WorkDone;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Counts what agents did, and keeps what the same work costs without them. */
@Repository
public class ValueRepository {

  /** The cost of a run has the cost of its team in it. The approvals of a team are looked up. */
  private static final String COUNT_WORK =
      """
      with recursive work as (
        select run_id, run_id as case_id
        from run
        where tenant_id = :tenantId and created_at >= :from and parent_run_id is null
          and mode not in ('TEST', 'TRIAL')
        union all
        select member.run_id, work.case_id
        from run member join work on member.parent_run_id = work.run_id
        where member.tenant_id = :tenantId and member.created_at >= :from
      ),
      decided as (
        select work.case_id, count(*) as approvals
        from work join approval using (run_id)
        where approval.tenant_id = :tenantId and approval.status = 'DECIDED'
        group by work.case_id
      )
      select agent_id, max(agent_name) as agent_name, currency,
             count(*) filter (where run.status = 'FINISHED') as cases,
             count(*) filter (where run.status in ('FAILED', 'STOPPED')) as failed,
             coalesce(sum(decided.approvals), 0) as approvals,
             sum(cost) as model_cost
      from run left join decided on decided.case_id = run.run_id
      where tenant_id = :tenantId and created_at >= :from and parent_run_id is null
        and mode not in ('TEST', 'TRIAL')
      group by agent_id, currency
      order by cases desc, agent_name
      """;

  private final JdbcClient jdbc;

  public ValueRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<WorkDone> countWork(UUID tenantId, Instant from) {
    return jdbc.sql(COUNT_WORK)
        .param("tenantId", tenantId)
        .param("from", Timestamp.from(from))
        .query(ValueRepository::toWork)
        .list();
  }

  public Map<UUID, WorkByHand> findAllByHand(UUID tenantId) {
    return jdbc
        .sql("select * from work_by_hand where tenant_id = :tenantId")
        .param("tenantId", tenantId)
        .query((row, number) -> Map.entry(row.getObject("agent_id", UUID.class), toByHand(row)))
        .list()
        .stream()
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
  }

  public void saveByHand(UUID tenantId, UUID agentId, WorkByHand byHand, String changedBy) {
    jdbc.sql(
            """
            insert into work_by_hand (tenant_id, agent_id, minutes_per_case, minutes_per_approval,
                                      cost_per_hour, currency, changed_by)
            values (:tenantId, :agentId, :minutesPerCase, :minutesPerApproval, :costPerHour, :currency,
                    :changedBy)
            on conflict (tenant_id, agent_id) do update
            set minutes_per_case = excluded.minutes_per_case,
                minutes_per_approval = excluded.minutes_per_approval,
                cost_per_hour = excluded.cost_per_hour, currency = excluded.currency,
                changed_by = excluded.changed_by, changed_at = now()
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("minutesPerCase", byHand.minutesPerCase())
        .param("minutesPerApproval", byHand.minutesPerApproval())
        .param("costPerHour", byHand.costPerHour())
        .param("currency", byHand.currency())
        .param("changedBy", changedBy)
        .update();
  }

  private static WorkDone toWork(ResultSet row, int number) throws SQLException {
    return new WorkDone(
        row.getObject("agent_id", UUID.class),
        row.getString("agent_name"),
        row.getInt("cases"),
        row.getInt("failed"),
        row.getInt("approvals"),
        row.getBigDecimal("model_cost"),
        row.getString("currency"));
  }

  private static WorkByHand toByHand(ResultSet row) throws SQLException {
    return new WorkByHand(
        row.getBigDecimal("minutes_per_case"),
        row.getBigDecimal("minutes_per_approval"),
        row.getBigDecimal("cost_per_hour"),
        row.getString("currency"));
  }
}
