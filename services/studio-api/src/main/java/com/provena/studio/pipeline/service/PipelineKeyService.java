package com.provena.studio.pipeline.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.studio.agent.service.BuildAgentService;
import com.provena.studio.pipeline.model.MadeKey;
import com.provena.studio.pipeline.model.NewKey;
import com.provena.studio.pipeline.model.PipelineKey;
import com.provena.studio.pipeline.repository.PipelineKeyRepository;
import com.provena.studio.pipeline.rules.KeyRules;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets builders make and remove keys for build pipelines. */
@Service
public class PipelineKeyService {

  private final PipelineKeyRepository pipelineKeyRepository;
  private final BuildAgentService buildAgentService;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;
  private final SecureRandom chance = new SecureRandom();

  public PipelineKeyService(
      PipelineKeyRepository pipelineKeyRepository,
      BuildAgentService buildAgentService,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.pipelineKeyRepository = pipelineKeyRepository;
    this.buildAgentService = buildAgentService;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public MadeKey add(Caller caller, UUID agentId, NewKey request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    buildAgentService.require(tenantId, agentId);
    UUID keyId = UUID.randomUUID();
    String secret = KeyRules.write(tenantId, keyId, chance);
    byte[] hash = KeyRules.read(secret).orElseThrow().hash();
    PipelineKey key =
        new PipelineKey(keyId, agentId, request.name(), hash, caller.name(), Instant.now(), null);
    tenantSession.inTransaction(
        tenantId,
        () -> {
          pipelineKeyRepository.add(tenantId, key);
          auditRepository.add(
              caller, "pipeline-key.add", agentId.toString(), Map.of("name", request.name()));
        });
    return new MadeKey(key, secret);
  }

  public List<PipelineKey> list(Caller caller, UUID agentId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    return tenantSession.inTransaction(
        caller.tenantId(), () -> pipelineKeyRepository.findAll(caller.tenantId(), agentId));
  }

  public void remove(Caller caller, UUID agentId, UUID keyId) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> {
          if (!pipelineKeyRepository.delete(caller.tenantId(), agentId, keyId)) {
            throw new NotFoundException("The key");
          }
          auditRepository.add(
              caller, "pipeline-key.remove", agentId.toString(), Map.of("keyId", keyId));
        });
  }
}
