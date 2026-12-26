package com.provena.tools.call.service;

import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.tools.call.repository.ToolCallRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Deletes tool calls of runs that nobody needs any more. The totals of each day stay. */
@Service
public class ForgetCallsService {

  private final ToolCallRepository toolCallRepository;
  private final TenantSession tenantSession;

  public ForgetCallsService(ToolCallRepository toolCallRepository, TenantSession tenantSession) {
    this.toolCallRepository = toolCallRepository;
    this.tenantSession = tenantSession;
  }

  public void forget(Caller caller, List<UUID> runIds) {
    tenantSession.inTransaction(
        caller.tenantId(), () -> toolCallRepository.deleteOfRuns(caller.tenantId(), runIds));
  }
}
