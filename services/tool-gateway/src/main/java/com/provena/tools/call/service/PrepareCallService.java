package com.provena.tools.call.service;

import com.provena.contract.tool.RunContext;
import com.provena.contract.tool.ToolCallRequest;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.release.model.ReleasedAgent;
import com.provena.release.repository.ReleaseRepository;
import com.provena.spec.AgentSpec;
import com.provena.spec.ArgumentCheck;
import com.provena.spec.RunMode;
import com.provena.spec.ToolGrant;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.repository.ToolRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Makes the first checks: is the agent released, does it have this tool, and do the values fit? */
@Service
public class PrepareCallService {

  private final TenantSession tenantSession;
  private final ToolRepository toolRepository;
  private final ReleaseRepository releaseRepository;

  public PrepareCallService(
      TenantSession tenantSession,
      ToolRepository toolRepository,
      ReleaseRepository releaseRepository) {
    this.tenantSession = tenantSession;
    this.toolRepository = toolRepository;
    this.releaseRepository = releaseRepository;
  }

  public Preparation prepare(Caller caller, ToolCallRequest request) {
    return tenantSession.inTransaction(caller.tenantId(), () -> check(caller, request));
  }

  private Preparation check(Caller caller, ToolCallRequest request) {
    UUID tenantId = caller.tenantId();
    RunContext run = request.run();
    Optional<ReleasedAgent> agent = releaseRepository.find(tenantId, run.agentId(), run.version());
    if (agent.isEmpty()) {
      return Preparation.refused("This agent version is not known here");
    }
    boolean isTest = run.mode() == RunMode.TEST;
    if (!isTest && !agent.get().isApprovedForLive()) {
      return Preparation.refused("This agent version has not passed its release gate");
    }
    // The mode comes from our own copy, so a pause or a change works at once, even in a running
    // run.
    Optional<Deployment> deployment = releaseRepository.findDeployment(tenantId, run.agentId());
    if (!isTest && deployment.map(Deployment::isPaused).orElse(true)) {
      return Preparation.refused("This agent is paused");
    }
    AgentSpec spec = agent.get().bundle().spec();
    Optional<ToolGrant> grant = spec.grantFor(request.tool());
    Optional<Tool> tool = toolRepository.find(tenantId, request.tool());
    if (grant.isEmpty() || tool.isEmpty() || !parentAllows(tenantId, request, spec)) {
      return Preparation.refused("This agent does not have the tool " + request.tool());
    }
    List<String> problems = ArgumentCheck.problemsIn(request.arguments(), tool.get().inputSchema());
    if (!problems.isEmpty()) {
      return Preparation.refused("The values do not fit: " + String.join("; ", problems));
    }
    // A test and a trial never change anything, so a run may always choose them.
    boolean isHarmless = isTest || run.mode() == RunMode.TRIAL;
    RunMode mode = isHarmless ? run.mode() : deployment.get().mode();
    return Preparation.ready(
        new PreparedCall(caller, request, tool.get(), grant.get(), mode, spec.sandbox()));
  }

  /** A team member may use only the tools that its master lends it. */
  private boolean parentAllows(UUID tenantId, ToolCallRequest request, AgentSpec spec) {
    RunContext run = request.run();
    if (run.parentAgentId() == null || run.parentVersion() == null) {
      return true;
    }
    return releaseRepository
        .find(tenantId, run.parentAgentId(), run.parentVersion())
        .map(parent -> parent.bundle().spec().team())
        .orElse(List.of())
        .stream()
        .filter(member -> member.agent().equals(spec.id()))
        .anyMatch(member -> member.tools().contains(request.tool()));
  }

  /** Either a call that is ready, or the reason why it is refused. */
  public record Preparation(@Nullable PreparedCall call, @Nullable String refusal) {
    static Preparation ready(PreparedCall call) {
      return new Preparation(call, null);
    }

    static Preparation refused(String reason) {
      return new Preparation(null, reason);
    }
  }
}
