package com.provena.runtime.quality.repository;

import com.provena.runtime.quality.model.DayScore;
import com.provena.runtime.quality.model.MetricSummary;
import com.provena.runtime.quality.model.RecentScore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Counts the scores of real runs. Tests and trials are left out. */
@Repository
public class LiveScoreRepository {

  private static final String SUM_UP =
      """
      with measured as (
        select *, row_number() over (partition by metric order by score, created_at desc) as place
        from run_score
        where tenant_id = :tenantId and agent_id = :agentId and created_at >= :from
          and mode in ('LIVE', 'SUGGEST')
      ),
      totals as (
        select metric, avg(score) as average, count(*) as runs from measured group by metric
      )
      select metric, average, runs, min_score, run_id, score, reason
      from measured join totals using (metric)
      where place = 1
      order by average, metric
      """;

  private final JdbcClient jdbc;

  public LiveScoreRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Only one version counts. The bad runs of an old one say nothing about the new one. */
  public List<RecentScore> findNewest(UUID tenantId, UUID agentId, int version, int runs) {
    return jdbc.sql(
            """
            select metric, avg(score) as average, count(*) as runs
            from (
              select metric, score,
                     row_number() over (partition by metric order by created_at desc) as place
              from run_score
              where tenant_id = :tenantId and agent_id = :agentId and version = :version
                and mode in ('LIVE', 'SUGGEST')
            ) newest
            where place <= :runs
            group by metric
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("version", version)
        .param("runs", runs)
        .query((row, number) ->
            new RecentScore(row.getString("metric"), row.getDouble("average"), row.getInt("runs")))
        .list();
  }

  public List<MetricSummary> sumUp(UUID tenantId, UUID agentId, Instant from) {
    return jdbc.sql(SUM_UP)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("from", Timestamp.from(from))
        .query(LiveScoreRepository::toSummary)
        .list();
  }

  public List<DayScore> countByDay(UUID tenantId, UUID agentId, Instant from) {
    return jdbc.sql(
            """
            select (created_at at time zone 'utc')::date as day, metric,
                   avg(score) as average, count(*) as runs
            from run_score
            where tenant_id = :tenantId and agent_id = :agentId and created_at >= :from
              and mode in ('LIVE', 'SUGGEST')
            group by day, metric
            order by day, metric
            """)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("from", Timestamp.from(from))
        .query((row, number) ->
            new DayScore(
                row.getObject("day", LocalDate.class),
                row.getString("metric"),
                row.getDouble("average"),
                row.getInt("runs")))
        .list();
  }

  private static MetricSummary toSummary(ResultSet row, int number) throws SQLException {
    return new MetricSummary(
        row.getString("metric"),
        row.getDouble("average"),
        row.getInt("runs"),
        row.getObject("min_score", Double.class),
        row.getObject("run_id", UUID.class),
        row.getDouble("score"),
        row.getString("reason"));
  }
}
