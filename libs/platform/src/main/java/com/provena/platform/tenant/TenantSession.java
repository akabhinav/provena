package com.provena.platform.tenant;

import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Tells Postgres which tenant the current transaction belongs to. Other rows then disappear. */
@Component
public class TenantSession {

  private final JdbcClient jdbc;
  private final TransactionTemplate transaction;

  public TenantSession(JdbcClient jdbc, PlatformTransactionManager transactionManager) {
    this.jdbc = jdbc;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  /** Use inside a method that already has a transaction. */
  public void open(UUID tenantId) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("A tenant session needs an open transaction");
    }
    jdbc.sql("select set_config('app.tenant_id', :tenantId, true)")
        .param("tenantId", tenantId.toString())
        .query(String.class)
        .single();
  }

  /** Runs one short transaction for one tenant. */
  public <T> T inTransaction(UUID tenantId, Supplier<T> work) {
    return transaction.execute(status -> {
      open(tenantId);
      return work.get();
    });
  }

  public void inTransaction(UUID tenantId, Runnable work) {
    inTransaction(
        tenantId,
        () -> {
          work.run();
          return true;
        });
  }
}
