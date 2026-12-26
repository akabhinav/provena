package com.provena.runtime.privacy.service;

import com.provena.platform.security.Caller;
import com.provena.platform.storage.ObjectStore;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.privacy.repository.ForgetRepository;
import com.provena.runtime.run.client.ToolGatewayClient;
import com.provena.runtime.run.service.RunContentService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Deletes runs for good: their content, what the apps answered, and their rows. The rows go last,
 * so after a crash the next round finds the same runs again.
 */
@Service
public class ForgetRunsService {

  private final ForgetRepository forgetRepository;
  private final ObjectStore objectStore;
  private final ToolGatewayClient toolGatewayClient;
  private final TenantSession tenantSession;

  public ForgetRunsService(
      ForgetRepository forgetRepository,
      ObjectStore objectStore,
      ToolGatewayClient toolGatewayClient,
      TenantSession tenantSession) {
    this.forgetRepository = forgetRepository;
    this.objectStore = objectStore;
    this.toolGatewayClient = toolGatewayClient;
    this.tenantSession = tenantSession;
  }

  /** Memories live longer than the run they come from, unless a person wants to be forgotten. */
  void forget(UUID tenantId, List<UUID> runIds, boolean withMemories) {
    if (runIds.isEmpty()) {
      return;
    }
    toolGatewayClient.forgetRuns(Caller.service(tenantId, "agent-runtime"), runIds);
    runIds.forEach(runId -> objectStore.deleteAll(tenantId, RunContentService.folderOf(runId)));
    tenantSession.inTransaction(
        tenantId,
        () -> {
          if (withMemories) {
            forgetRepository.deleteMemoriesFrom(tenantId, runIds);
          }
          forgetRepository.deleteRuns(tenantId, runIds);
        });
  }
}
