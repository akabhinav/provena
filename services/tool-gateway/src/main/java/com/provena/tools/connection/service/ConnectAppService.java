package com.provena.tools.connection.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.ConnectionView;
import com.provena.tools.connection.model.NewConnection;
import com.provena.tools.connection.repository.ConnectionRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Connects and disconnects business apps. */
@Service
public class ConnectAppService {

  private final ConnectionRepository connectionRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final AppSafety appSafety;

  public ConnectAppService(
      ConnectionRepository connectionRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      AppSafety appSafety) {
    this.connectionRepository = connectionRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.appSafety = appSafety;
  }

  public ConnectionView connect(Caller caller, NewConnection request) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    if (request.login().method() == Connection.Login.Method.SIGN_IN) {
      throw new InvalidRequestException("Sign in at the page of this app first");
    }
    appSafety.requireSafe(request);
    Connection connection =
        new Connection(
            UUID.randomUUID(),
            request.name(),
            request.kind(),
            request.address(),
            request.login(),
            appSafety.lock(caller.tenantId(), request.secret()));
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> {
          connectionRepository.save(caller.tenantId(), connection);
          auditRepository.add(
              caller, "connection.add", request.name(), Map.of("address", request.address()));
        });
    return connection.view();
  }

  @Transactional(readOnly = true)
  public List<ConnectionView> list(UUID tenantId) {
    tenantSession.open(tenantId);
    return connectionRepository.findAll(tenantId).stream().map(Connection::view).toList();
  }

  @Transactional
  public void disconnect(Caller caller, UUID connectionId) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    tenantSession.open(caller.tenantId());
    if (!connectionRepository.delete(caller.tenantId(), connectionId)) {
      throw new NotFoundException("The connection");
    }
    auditRepository.add(caller, "connection.remove", connectionId.toString(), Map.of());
  }
}
