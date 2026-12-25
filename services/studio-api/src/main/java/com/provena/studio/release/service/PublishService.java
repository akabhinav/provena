package com.provena.studio.release.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.spec.RunMode;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.model.ChangeDeployment;
import com.provena.studio.release.repository.LiveAgentRepository;
import com.provena.studio.release.repository.ReleaseOutboxRepository;
import com.provena.studio.release.repository.VersionRepository;
import com.provena.studio.release.rules.DeploymentRules;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Puts versions live, moves back to an older one, and pauses agents. */
@Service
public class PublishService {

  private final VersionRepository versionRepository;
  private final LiveAgentRepository liveAgentRepository;
  private final ReleaseOutboxRepository releaseOutboxRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public PublishService(
      VersionRepository versionRepository,
      LiveAgentRepository liveAgentRepository,
      ReleaseOutboxRepository releaseOutboxRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.versionRepository = versionRepository;
    this.liveAgentRepository = liveAgentRepository;
    this.releaseOutboxRepository = releaseOutboxRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  @Transactional
  public Deployment publish(Caller caller, UUID agentId, int version) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    tenantSession.open(tenantId);
    AgentVersion found =
        versionRepository
            .find(tenantId, agentId, version)
            .orElseThrow(() -> new NotFoundException("The version"));
    if (!versionRepository.markPublished(tenantId, agentId, version)) {
      throw new ConflictException("not_passed", "This version has not passed its release gate");
    }
    // A new version keeps the mode of the old one. The first one starts as its spec says.
    RunMode mode =
        liveAgentRepository
            .find(tenantId, agentId)
            .map(Deployment::mode)
            .orElse(found.bundle().spec().rollout().startIn());
    if (mode == RunMode.LIVE) {
      requireMayGoLive(caller);
    }
    return save(caller, new Deployment(agentId, version, mode, false), "agent.publish");
  }

  /** Rollback is this too: the pointer moves to an older version that was already published. */
  @Transactional
  public Deployment change(Caller caller, UUID agentId, ChangeDeployment request) {
    UUID tenantId = caller.tenantId();
    tenantSession.open(tenantId);
    Deployment current =
        liveAgentRepository
            .find(tenantId, agentId)
            .orElseThrow(() -> new NotFoundException("A published version of this agent"));
    if (DeploymentRules.needsManager(current, request)) {
      requireMayGoLive(caller);
    }
    // In an emergency, anybody who builds or approves may pause an agent.
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    boolean isPublished =
        versionRepository
            .find(tenantId, agentId, request.liveVersion())
            .map(version -> version.status() == AgentVersion.Status.PUBLISHED)
            .orElse(false);
    if (!isPublished || !isForRealWork(request.mode())) {
      throw new ConflictException("not_published", "Only a published version can be live");
    }
    return save(
        caller,
        new Deployment(agentId, request.liveVersion(), request.mode(), request.isPaused()),
        "agent.deploy");
  }

  @Transactional(readOnly = true)
  public boolean isSent(Caller caller, UUID agentId) {
    tenantSession.open(caller.tenantId());
    return releaseOutboxRepository.isSent(caller.tenantId(), agentId);
  }

  private static boolean isForRealWork(RunMode mode) {
    return mode == RunMode.SUGGEST || mode == RunMode.LIVE;
  }

  private void requireMayGoLive(Caller caller) {
    RoleRules.requireAny(caller, Roles.MANAGER, Roles.ADMIN);
  }

  private Deployment save(Caller caller, Deployment deployment, String action) {
    liveAgentRepository.save(caller.tenantId(), deployment);
    releaseOutboxRepository.add(caller.tenantId(), deployment.agentId());
    auditRepository.add(
        caller,
        action,
        deployment.agentId().toString(),
        Map.of(
            "version", deployment.liveVersion(),
            "mode", deployment.mode(),
            "paused", deployment.isPaused()));
    return deployment;
  }
}
