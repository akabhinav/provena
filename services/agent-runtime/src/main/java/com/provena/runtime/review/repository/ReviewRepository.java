package com.provena.runtime.review.repository;

import com.provena.runtime.review.model.Agreement;
import com.provena.runtime.review.model.ReviewReason;
import com.provena.runtime.review.model.Thumbs;
import com.provena.runtime.review.model.WaitingRun;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Finds the runs that people should look at, and counts how often they agree with the judge. */
@Repository
public class ReviewRepository {

  /** Without a goal of its own, a metric is good enough from 60 of 100, as the studio shows it. */
  private static final String JUDGED =
      """
      with judged as (
        select run_id, bool_and(score >= coalesce(min_score, 0.6)) as is_good,
               max(created_at) as created_at
        from run_score
        where tenant_id = :tenantId and agent_id = :agentId and created_at >= :from
          and mode in ('LIVE', 'SUGGEST')
        group by run_id
      ),
      liked as (
        select run_id, bool_and(is_good) as is_good, max(created_at) as created_at
        from run_feedback
        where tenant_id = :tenantId and agent_id = :agentId and created_at >= :from
        group by run_id
      ),
      reviewed as (
        select run_id, is_good from run_review
        where tenant_id = :tenantId and agent_id = :agentId
      )
      """;

  private static final String WAITING =
      """
      , candidates as (
        select run_id, 'THUMBS_DOWN' as reason, 1 as place, created_at from liked where not is_good
        union all
        select run_id, 'LOW_SCORE', 2, created_at from judged where not is_good
        union all
        (select run_id, 'CHECK_JUDGE', 3, created_at from judged
         where is_good and run_id not in (select run_id from reviewed)
         order by created_at desc limit :goodOnes)
      )
      select run_id, reason
      from (select distinct on (run_id) * from candidates order by run_id, place) one
      where run_id not in (select run_id from reviewed)
      order by place, created_at desc
      limit :limit
      """;

  /** A close look counts more than a thumb. */
  private static final String AGREE =
      """
      , people as (
        select run_id, is_good from reviewed
        union all
        select run_id, is_good from liked where run_id not in (select run_id from reviewed)
      )
      select count(*) as both_looked,
             count(*) filter (where judged.is_good and not people.is_good) as too_kind,
             count(*) filter (where people.is_good and not judged.is_good) as too_strict
      from judged join people using (run_id)
      """;

  private final JdbcClient jdbc;

  public ReviewRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** The good ones at the end of the list are few. They are there to check the judge. */
  public List<WaitingRun> findWaiting(UUID tenantId, UUID agentId, Instant from) {
    return ask(JUDGED + WAITING, tenantId, agentId, from)
        .param("goodOnes", 3)
        .param("limit", 20)
        .query((row, number) ->
            new WaitingRun(
                row.getObject("run_id", UUID.class), ReviewReason.valueOf(row.getString("reason"))))
        .list();
  }

  public Agreement countAgreement(UUID tenantId, UUID agentId, Instant from) {
    return ask(JUDGED + AGREE, tenantId, agentId, from)
        .query((row, number) ->
            new Agreement(
                row.getInt("both_looked"), row.getInt("too_kind"), row.getInt("too_strict")))
        .single();
  }

  public Thumbs countThumbs(UUID tenantId, UUID agentId, Instant from) {
    return ask(
            """
            select count(*) filter (where is_good) as up, count(*) filter (where not is_good) as down
            from run_feedback
            where tenant_id = :tenantId and agent_id = :agentId and created_at >= :from
            """,
            tenantId,
            agentId,
            from)
        .query((row, number) -> new Thumbs(row.getInt("up"), row.getInt("down")))
        .single();
  }

  private JdbcClient.StatementSpec ask(String sql, UUID tenantId, UUID agentId, Instant from) {
    return jdbc.sql(sql)
        .param("tenantId", tenantId)
        .param("agentId", agentId)
        .param("from", Timestamp.from(from));
  }
}
