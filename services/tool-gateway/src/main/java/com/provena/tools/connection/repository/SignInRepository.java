package com.provena.tools.connection.repository;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Remembers who has left for the page of an app. Each entry works once and for a short time. */
@Repository
public class SignInRepository {

  private final JdbcClient jdbc;

  public SignInRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, String userId, Entry entry, Duration time) {
    jdbc.sql("delete from app_sign_in where tenant_id = :tenantId and expires_at < now()")
        .param("tenantId", tenantId)
        .update();
    jdbc.sql(
            """
            insert into app_sign_in (tenant_id, state_hash, user_id, locked, expires_at)
            values (:tenantId, :stateHash, :userId, :locked, now() + make_interval(secs => :seconds))
            """)
        .param("tenantId", tenantId)
        .param("stateHash", entry.stateHash())
        .param("userId", userId)
        .param("locked", entry.locked())
        .param("seconds", time.toSeconds())
        .update();
  }

  /** Only the person who left can come back. */
  public Optional<byte[]> take(UUID tenantId, String userId, String stateHash) {
    return jdbc.sql(
            """
            delete from app_sign_in
            where tenant_id = :tenantId and state_hash = :stateHash and user_id = :userId
              and expires_at > now()
            returning locked
            """)
        .param("tenantId", tenantId)
        .param("stateHash", stateHash)
        .param("userId", userId)
        .query((row, number) -> row.getBytes("locked"))
        .optional();
  }

  /** A sign-in under a hash of its state, so nobody can read the state from the database. */
  public record Entry(String stateHash, byte[] locked) {}
}
