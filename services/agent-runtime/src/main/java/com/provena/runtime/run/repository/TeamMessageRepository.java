package com.provena.runtime.run.repository;

import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.model.TeamMessage;
import com.provena.spec.SpecJson;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores what the agents of a case say to each other. */
@Repository
public class TeamMessageRepository {

  private final JdbcClient jdbc;

  public TeamMessageRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** A message that is sent again after a crash is still one message. */
  public void save(UUID tenantId, TeamMessage message) {
    jdbc.sql(
            """
            insert into team_message
              (tenant_id, message_id, case_run_id, kind, from_agent, to_agent, from_run_id, to_run_id,
               content, status)
            values (:tenantId, :messageId, :caseRunId, :kind, :from, :to, :fromRunId, :toRunId,
                    cast(:content as jsonb), :status)
            on conflict do nothing
            """)
        .param("tenantId", tenantId)
        .param("messageId", message.messageId())
        .param("caseRunId", message.caseRunId())
        .param("kind", message.kind().name())
        .param("from", message.from())
        .param("to", message.to())
        .param("fromRunId", message.fromRunId())
        .param("toRunId", message.toRunId(), Types.OTHER)
        .param("content", SpecJson.write(message.text()))
        .param("status", message.status().name())
        .update();
  }

  public void saveAnswer(
      UUID tenantId, UUID messageId, ContentRef answer, TeamMessage.Status status) {
    jdbc.sql(
            """
            update team_message
            set answer = cast(:answer as jsonb), status = :status, answered_at = now()
            where tenant_id = :tenantId and message_id = :messageId and answered_at is null
            """)
        .param("answer", SpecJson.write(answer))
        .param("status", status.name())
        .param("tenantId", tenantId)
        .param("messageId", messageId)
        .update();
  }

  public List<TeamMessage> findAll(UUID tenantId, UUID caseRunId) {
    return jdbc.sql(
            """
            select * from team_message
            where tenant_id = :tenantId and case_run_id = :caseRunId
            order by sent_at, message_id
            """)
        .param("tenantId", tenantId)
        .param("caseRunId", caseRunId)
        .query(TeamMessageRepository::toMessage)
        .list();
  }

  /** Counts the other messages, so that sending one again gives the same result. */
  public int countOthers(UUID tenantId, UUID caseRunId, UUID messageId) {
    return jdbc.sql(
            """
            select count(*) from team_message
            where tenant_id = :tenantId and case_run_id = :caseRunId and message_id <> :messageId
            """)
        .param("tenantId", tenantId)
        .param("caseRunId", caseRunId)
        .param("messageId", messageId)
        .query(Integer.class)
        .single();
  }

  /**
   * Gives each new note to one reader only. The same reader gets it again if it asks again, because
   * its first answer may have been lost in a crash.
   */
  public List<TeamMessage> takeNotes(UUID tenantId, UUID caseRunId, String reader, String readBy) {
    jdbc.sql(
            """
            update team_message set status = 'READ', read_by = :readBy, answered_at = now()
            where tenant_id = :tenantId and case_run_id = :caseRunId and to_agent = :reader
              and kind = 'NOTE' and read_by is null
            """)
        .param("readBy", readBy)
        .param("tenantId", tenantId)
        .param("caseRunId", caseRunId)
        .param("reader", reader)
        .update();
    return jdbc.sql(
            """
            select * from team_message
            where tenant_id = :tenantId and case_run_id = :caseRunId and read_by = :readBy
            order by sent_at, message_id
            """)
        .param("tenantId", tenantId)
        .param("caseRunId", caseRunId)
        .param("readBy", readBy)
        .query(TeamMessageRepository::toMessage)
        .list();
  }

  private static TeamMessage toMessage(ResultSet row, int number) throws SQLException {
    String answer = row.getString("answer");
    Timestamp answeredAt = row.getTimestamp("answered_at");
    return new TeamMessage(
        row.getObject("message_id", UUID.class),
        row.getObject("case_run_id", UUID.class),
        TeamMessage.Kind.valueOf(row.getString("kind")),
        row.getString("from_agent"),
        row.getString("to_agent"),
        row.getObject("from_run_id", UUID.class),
        row.getObject("to_run_id", UUID.class),
        SpecJson.read(row.getString("content"), ContentRef.class),
        answer == null ? null : SpecJson.read(answer, ContentRef.class),
        TeamMessage.Status.valueOf(row.getString("status")),
        row.getTimestamp("sent_at").toInstant(),
        answeredAt == null ? null : answeredAt.toInstant());
  }
}
