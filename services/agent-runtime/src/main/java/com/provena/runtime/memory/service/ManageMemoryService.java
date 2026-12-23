package com.provena.runtime.memory.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.runtime.memory.model.AgentMemory;
import com.provena.runtime.memory.model.MemoryView;
import com.provena.runtime.memory.model.NewMemory;
import com.provena.runtime.memory.model.Reader;
import com.provena.runtime.memory.repository.MemoryRepository;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.spec.AgentSpec;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Lets people see, confirm, teach and delete what an agent remembers. Everybody can see and delete
 * what is kept about their own talks, and nobody else can.
 */
@Service
public class ManageMemoryService {

  private final MemoryStore memoryStore;
  private final MemoryRepository memoryRepository;
  private final AuditRepository auditRepository;
  private final FindAgentService findAgentService;
  private final TenantSession tenantSession;

  public ManageMemoryService(
      MemoryStore memoryStore,
      MemoryRepository memoryRepository,
      AuditRepository auditRepository,
      FindAgentService findAgentService,
      TenantSession tenantSession) {
    this.memoryStore = memoryStore;
    this.memoryRepository = memoryRepository;
    this.auditRepository = auditRepository;
    this.findAgentService = findAgentService;
    this.tenantSession = tenantSession;
  }

  public List<MemoryView> list(Caller caller, UUID agentId) {
    boolean seesCompany =
        caller.hasRole(Roles.BUILDER)
            || caller.hasRole(Roles.MANAGER)
            || caller.hasRole(Roles.ADMIN);
    return memoryStore.readFor(
        new Reader(caller.tenantId(), agentId, caller.userId(), seesCompany, false));
  }

  /**
   * What a person writes is trusted from the start, so it needs the same right as a confirmation.
   */
  public MemoryView teach(Caller caller, UUID agentId, NewMemory request) {
    RoleRules.requireAny(caller, Roles.MANAGER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    Deployment live = findAgentService.requireLive(tenantId, agentId);
    AgentSpec spec = findAgentService.bundle(tenantId, agentId, live.liveVersion()).spec();
    if (spec.memory() == null || !spec.memory().has(request.kind())) {
      throw new ConflictException("no_such_memory", "This agent does not keep that kind of memory");
    }
    AgentMemory memory =
        new AgentMemory(
            UUID.randomUUID(),
            agentId,
            spec.name(),
            request.kind(),
            null,
            spec.memory().shared(),
            false,
            memoryStore.lock(tenantId, request.text().strip()),
            null,
            caller.name(),
            Instant.now(),
            null);
    if (!memoryStore.save(tenantId, memory)) {
      throw new ConflictException("memory_full", "The memory of this agent is full");
    }
    audit(caller, "memory.add", memory);
    return memoryStore.open(tenantId, memory);
  }

  public void confirm(Caller caller, UUID memoryId) {
    RoleRules.requireAny(caller, Roles.MANAGER, Roles.ADMIN);
    AgentMemory memory = requireVisible(caller, memoryId);
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> memoryRepository.confirm(caller.tenantId(), memoryId, caller.name()));
    audit(caller, "memory.confirm", memory);
  }

  public void delete(Caller caller, UUID memoryId) {
    AgentMemory memory = requireVisible(caller, memoryId);
    if (memory.owner() == null) {
      RoleRules.requireAny(caller, Roles.MANAGER, Roles.ADMIN);
    }
    tenantSession.inTransaction(
        caller.tenantId(), () -> memoryRepository.delete(caller.tenantId(), memoryId));
    audit(caller, "memory.delete", memory);
  }

  private AgentMemory requireVisible(Caller caller, UUID memoryId) {
    return memoryStore
        .find(caller.tenantId(), memoryId)
        .filter(memory -> memory.owner() == null || memory.owner().equals(caller.userId()))
        .orElseThrow(() -> new NotFoundException("The memory"));
  }

  private void audit(Caller caller, String action, AgentMemory memory) {
    tenantSession.inTransaction(
        caller.tenantId(),
        () ->
            auditRepository.add(
                caller,
                action,
                memory.memoryId().toString(),
                Map.of("agent", memory.agentName(), "kind", memory.kind())));
  }
}
