package com.provena.tools.connection.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.tools.connection.model.AppTokens;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Connection.Login;
import com.provena.tools.connection.model.ConnectionView;
import com.provena.tools.connection.model.ImportRequest;
import com.provena.tools.connection.model.NewSignIn;
import com.provena.tools.connection.model.OpenSignIn;
import com.provena.tools.connection.repository.ConnectionRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Saves what an app gave us, and finds the tools of a new app. */
@Service
public class SaveSignInService {

  private final ConnectionRepository connectionRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final AppTokenService appTokenService;
  private final ImportToolsService importToolsService;

  public SaveSignInService(
      ConnectionRepository connectionRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession,
      AppTokenService appTokenService,
      ImportToolsService importToolsService) {
    this.connectionRepository = connectionRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
    this.appTokenService = appTokenService;
    this.importToolsService = importToolsService;
  }

  public ConnectionView save(Caller caller, OpenSignIn open, AppTokens tokens) {
    NewSignIn wanted = open.wanted();
    boolean isNew = open.connectionId() == null;
    Connection connection =
        new Connection(
            isNew ? UUID.randomUUID() : open.connectionId(),
            wanted.name(),
            wanted.kind(),
            wanted.address(),
            new Login(Login.Method.SIGN_IN, null, null, null, open.place()),
            appTokenService.lock(caller.tenantId(), tokens));
    tenantSession.inTransaction(caller.tenantId(), () -> write(caller, connection, isNew));
    if (isNew) {
      importTools(caller, connection, wanted);
    }
    return connection.view();
  }

  private void write(Caller caller, Connection connection, boolean isNew) {
    if (isNew) {
      connectionRepository.save(caller.tenantId(), connection);
    } else {
      connectionRepository.changeLogin(caller.tenantId(), connection);
    }
    String action = isNew ? "connection.add" : "connection.sign_in";
    Map<String, Object> details = Map.of("address", connection.address());
    auditRepository.add(caller, action, connection.name(), details);
  }

  /** An app without tools is of no use, so then nothing stays behind. */
  private void importTools(Caller caller, Connection connection, NewSignIn wanted) {
    UUID connectionId = connection.connectionId();
    try {
      importToolsService.importTools(caller, connectionId, new ImportRequest(wanted.openApi()));
    } catch (RuntimeException failure) {
      UUID tenantId = caller.tenantId();
      tenantSession.inTransaction(
          tenantId, () -> connectionRepository.delete(tenantId, connectionId));
      throw failure;
    }
  }
}
