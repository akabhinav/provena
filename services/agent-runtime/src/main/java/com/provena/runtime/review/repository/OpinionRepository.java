package com.provena.runtime.review.repository;

import com.provena.platform.security.Caller;
import com.provena.runtime.review.model.Opinion;
import com.provena.runtime.review.model.PersonOpinion;
import com.provena.runtime.run.model.RunRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores what people think of runs. */
@Repository
public class OpinionRepository {

  private final JdbcClient jdbc;

  public OpinionRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** A person who changes their mind replaces their own thumb. */
  public void saveThumb(Caller caller, RunRow run, Opinion opinion) {
    jdbc.sql(
            """
            insert into run_feedback
              (tenant_id, run_id, user_id, user_name, agent_id, is_good, comment)
            values (:tenantId, :runId, :userId, :userName, :agentId, :isGood, :comment)
            on conflict (tenant_id, run_id, user_id) do update
            set is_good = excluded.is_good, comment = excluded.comment, created_at = now()
            """)
        .params(valuesOf(caller, run, opinion))
        .update();
  }

  public void saveReview(Caller caller, RunRow run, Opinion opinion) {
    jdbc.sql(
            """
            insert into run_review
              (tenant_id, run_id, reviewer_id, reviewer_name, agent_id, is_good, comment)
            values (:tenantId, :runId, :userId, :userName, :agentId, :isGood, :comment)
            on conflict (tenant_id, run_id) do update
            set is_good = excluded.is_good, comment = excluded.comment, created_at = now(),
                reviewer_id = excluded.reviewer_id, reviewer_name = excluded.reviewer_name
            """)
        .params(valuesOf(caller, run, opinion))
        .update();
  }

  public List<PersonOpinion> findThumbs(UUID tenantId, UUID runId) {
    return jdbc.sql(
            """
            select user_id, user_name, is_good, comment, created_at
            from run_feedback
            where tenant_id = :tenantId and run_id = :runId
            order by created_at
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(OpinionRepository::toOpinion)
        .list();
  }

  public Optional<PersonOpinion> findReview(UUID tenantId, UUID runId) {
    return jdbc.sql(
            """
            select reviewer_id as user_id, reviewer_name as user_name, is_good, comment, created_at
            from run_review
            where tenant_id = :tenantId and run_id = :runId
            """)
        .param("tenantId", tenantId)
        .param("runId", runId)
        .query(OpinionRepository::toOpinion)
        .optional();
  }

  private static Map<String, Object> valuesOf(Caller caller, RunRow run, Opinion opinion) {
    Map<String, Object> values = new HashMap<>();
    values.put("tenantId", caller.tenantId());
    values.put("runId", run.runId());
    values.put("userId", caller.userId());
    values.put("userName", caller.name());
    values.put("agentId", run.agentId());
    values.put("isGood", opinion.isGood());
    values.put("comment", opinion.comment());
    return values;
  }

  private static PersonOpinion toOpinion(ResultSet row, int number) throws SQLException {
    return new PersonOpinion(
        row.getString("user_id"),
        row.getString("user_name"),
        row.getBoolean("is_good"),
        row.getString("comment"),
        row.getTimestamp("created_at").toInstant());
  }
}
