package com.provena.runtime.run.service;

import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.StartedRun;
import com.provena.runtime.run.repository.ReceivedEventRepository;
import com.provena.runtime.run.repository.RunQueueRepository;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.rules.InputRules;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Starts a run for an event. The same event always gives the same run. */
@Service
public class StartRunService {

  private static final int LONGEST_TITLE = 120;

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RunRepository runRepository;
  private final RunQueueRepository runQueueRepository;
  private final ReceivedEventRepository receivedEventRepository;
  private final TenantSession tenantSession;
  private final int mostWaiting;

  public StartRunService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RunRepository runRepository,
      RunQueueRepository runQueueRepository,
      ReceivedEventRepository receivedEventRepository,
      TenantSession tenantSession,
      @Value("${provena.runs.waiting-per-tenant}") int mostWaiting) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.runRepository = runRepository;
    this.runQueueRepository = runQueueRepository;
    this.receivedEventRepository = receivedEventRepository;
    this.tenantSession = tenantSession;
    this.mostWaiting = mostWaiting;
  }

  public StartedRun start(Caller caller, NewRun request) {
    UUID tenantId = caller.tenantId();
    Deployment live = findAgentService.requireLive(tenantId, request.agentId());
    AgentSpec spec = findAgentService.bundle(tenantId, live.agentId(), live.liveVersion()).spec();
    String text = InputRules.clean(spec, request.input());
    RunPlan plan = planFor(caller, request, live, spec);
    RunRow run = RunRow.queued(plan, request.origin(), spec.name(), titleOf(text));
    // The event, the run and its place in the queue are saved together, or not at all.
    return save(tenantId, request.eventKey(), run);
  }

  StartedRun save(UUID tenantId, String eventKey, RunRow run) {
    return tenantSession.inTransaction(tenantId, () -> saveOnce(tenantId, eventKey, run));
  }

  private StartedRun saveOnce(UUID tenantId, String eventKey, RunRow run) {
    Optional<UUID> earlierRun =
        receivedEventRepository.saveOrFindRun(tenantId, run.agentId(), eventKey, run.runId());
    if (earlierRun.isPresent()) {
      return new StartedRun(earlierRun.get(), false);
    }
    if (runQueueRepository.countWaiting(tenantId) >= mostWaiting) {
      throw new TryAgainLaterException("Too many runs are waiting. Please try again later", 60);
    }
    runRepository.save(tenantId, run);
    runQueueRepository.add(tenantId, run.runId(), run.agentId(), run.mode() == RunMode.TRIAL);
    return new StartedRun(run.runId(), true);
  }

  private RunPlan planFor(Caller caller, NewRun request, Deployment live, AgentSpec spec) {
    UUID runId = UUID.randomUUID();
    String text = InputRules.clean(spec, request.input());
    return new RunPlan(
        caller,
        runId,
        live.agentId(),
        live.liveVersion(),
        request.origin() == RunOrigin.TRIAL ? RunMode.TRIAL : live.mode(),
        request.isForUser(),
        contentService.saveInput(caller.tenantId(), runId, text, request.isOutsideText()),
        RunBudget.from(spec.limits()),
        request.conversationId(),
        request.replyTo(),
        null,
        null,
        null);
  }

  static String titleOf(String input) {
    String line = input.strip().replaceAll("\\s+", " ");
    return line.length() > LONGEST_TITLE ? line.substring(0, LONGEST_TITLE - 1) + "…" : line;
  }
}
