package com.provena.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.testing.TestDatabase;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;

class TenantIsolationTest {

  private static final UUID TENANT_A = UUID.randomUUID();
  private static final UUID TENANT_B = UUID.randomUUID();

  private final DataSource database = TestDatabase.create("isolation");
  private final JdbcClient jdbc = JdbcClient.create(database);
  private final TenantSession session =
      new TenantSession(jdbc, new JdbcTransactionManager(database));
  private final AuditRepository audit = new AuditRepository(jdbc);

  @Test
  void aTenantSeesOnlyItsOwnRows() {
    session.inTransaction(TENANT_A, () -> audit.add(caller(TENANT_A), "publish", "a", Map.of()));

    assertThat(rowsSeenBy(TENANT_A)).isPositive();
    assertThat(rowsSeenBy(TENANT_B)).isZero();
  }

  @Test
  void aTenantCannotWriteForAnotherTenant() {
    assertThatThrownBy(() ->
            session.inTransaction(
                TENANT_B, () -> audit.add(caller(TENANT_A), "publish", "a", Map.of())))
        .hasMessageContaining("row-level security");
  }

  @Test
  void withoutATenantSessionNothingIsVisible() {
    session.inTransaction(TENANT_A, () -> audit.add(caller(TENANT_A), "publish", "a", Map.of()));

    assertThat(jdbc.sql("select count(*) from audit_event").query(Integer.class).single()).isZero();
  }

  @Test
  void nobodyCanChangeTheAuditLog() {
    assertThatThrownBy(() ->
            session.inTransaction(
                TENANT_A, () -> jdbc.sql("update audit_event set actor = 'x'").update()))
        .hasMessageContaining("permission denied");
  }

  private Integer rowsSeenBy(UUID tenant) {
    return session.inTransaction(
        tenant, () -> jdbc.sql("select count(*) from audit_event").query(Integer.class).single());
  }

  private static Caller caller(UUID tenant) {
    return new Caller(tenant, "user-1", "User", Set.of());
  }
}
