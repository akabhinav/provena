package com.provena.runtime.run.service;

import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.release.model.ReleasedAgent;
import com.provena.release.repository.ReleaseRepository;
import com.provena.runtime.run.model.RunPlan;
import com.provena.spec.AgentBundle;
import com.provena.spec.TeamMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Finds the version of an agent that a run must use. */
@Service
public class FindAgentService {

  private final ReleaseRepository releaseRepository;
  private final TenantSession tenantSession;

  public FindAgentService(ReleaseRepository releaseRepository, TenantSession tenantSession) {
    this.releaseRepository = releaseRepository;
    this.tenantSession = tenantSession;
  }

  /** The exact version that the run started with, even if a newer one is live by now. */
  public AgentBundle bundleOf(RunPlan plan) {
    return bundle(plan.tenantId(), plan.agentId(), plan.version());
  }

  public AgentBundle bundle(UUID tenantId, UUID agentId, int version) {
    return tenantSession
        .inTransaction(tenantId, () -> releaseRepository.find(tenantId, agentId, version))
        .map(ReleasedAgent::bundle)
        .orElseThrow(() -> new NotFoundException("The agent"));
  }

  public Deployment requireLive(UUID tenantId, UUID agentId) {
    return requireRunning(
        tenantSession.inTransaction(
            tenantId, () -> releaseRepository.findDeployment(tenantId, agentId)));
  }

  public Deployment requireLive(UUID tenantId, String agentName) {
    return requireRunning(
        tenantSession.inTransaction(
            tenantId, () -> releaseRepository.findDeploymentByName(tenantId, agentName)));
  }

  /** The tools that a master lends to this run, or nothing if the run has no master. */
  public @Nullable List<String> lentTools(RunPlan plan, AgentBundle bundle) {
    if (plan.parent() == null) {
      return null;
    }
    return bundle(plan.tenantId(), plan.parent().agentId(), plan.parent().version())
        .spec()
        .team()
        .stream()
        .filter(member -> member.agent().equals(bundle.spec().id()))
        .findFirst()
        .map(TeamMember::tools)
        .orElse(List.of());
  }

  private Deployment requireRunning(Optional<Deployment> deployment) {
    Deployment found =
        deployment.orElseThrow(() -> new NotFoundException("A live version of this agent"));
    if (found.isPaused()) {
      throw new ConflictException("agent_paused", "This agent is paused");
    }
    return found;
  }
}
