package com.provena.runtime.run.service;

import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.TeamAsk;
import com.provena.runtime.run.model.TeamPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.runtime.run.repository.RunQueueRepository;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.rules.TeamRules;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Creates the run of a team member, and brings its answer back to the master. */
@Service
public class TeamRunService {

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final RunRepository runRepository;
  private final RunQueueRepository runQueueRepository;
  private final TenantSession tenantSession;

  public TeamRunService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      RunRepository runRepository,
      RunQueueRepository runQueueRepository,
      TenantSession tenantSession) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.runRepository = runRepository;
    this.runQueueRepository = runQueueRepository;
    this.tenantSession = tenantSession;
  }

  public TeamPlan prepare(TeamAsk teamAsk) {
    RunPlan master = teamAsk.ask().plan();
    AgentSpec masterSpec = findAgentService.bundleOf(master).spec();
    String memberName = String.valueOf(teamAsk.ask().arguments().get("agent"));
    Optional<String> refusal = TeamRules.refusal(masterSpec, memberName, master.depth());
    if (refusal.isPresent()) {
      return new TeamPlan(null, refusal.get());
    }
    Deployment member;
    try {
      member = findAgentService.requireLive(master.tenantId(), memberName);
    } catch (NotFoundException | ConflictException unavailable) {
      return new TeamPlan(null, memberName + " cannot work now: " + unavailable.getMessage());
    }
    AgentSpec spec =
        findAgentService.bundle(master.tenantId(), member.agentId(), member.liveVersion()).spec();
    RunPlan plan = planFor(teamAsk, member, RunBudget.from(spec.limits()));
    save(plan, spec);
    return new TeamPlan(plan, null);
  }

  public ToolStep saveAnswer(ToolAsk ask, RunResult result) {
    UUID tenantId = ask.plan().tenantId();
    boolean isFinished = result.status() == RunStatus.FINISHED && result.answer() != null;
    String text =
        isFinished
            ? contentService.load(tenantId, result.answer())
            : "The team member did not finish: " + result.reason();
    // The member may have read outside text, so its words are framed like any other outside text.
    ContentRef message = contentService.saveToolMessage(ask, text, true);
    record(ask, result, message);
    ToolOutcome.Status status =
        isFinished ? ToolOutcome.Status.FINISHED : ToolOutcome.Status.FAILED;
    return new ToolStep(
        status,
        message,
        Map.of("text", text),
        result.reason(),
        true,
        null,
        result.tokens(),
        result.cost());
  }

  private void record(ToolAsk ask, RunResult result, ContentRef message) {
    String name = RunContentService.nameOf(ask.callId());
    recordStepService.record(
        ask.plan().tenantId(),
        new StepRow(
            ask.plan().runId(),
            name,
            StepSummary.StepKind.TEAM,
            String.valueOf(ask.arguments().get("agent")),
            result.status().name().toLowerCase(Locale.ROOT),
            contentService.saveText(ask.plan(), name + "-input", SpecJson.write(ask.arguments())),
            message,
            result.tokens(),
            result.cost(),
            0));
  }

  private RunPlan planFor(TeamAsk teamAsk, Deployment member, RunBudget own) {
    RunPlan master = teamAsk.ask().plan();
    RunBudget share = teamAsk.budget();
    RunBudget budget =
        new RunBudget(
            Math.min(own.steps(), share.steps()),
            Math.min(own.millis(), share.millis()),
            Math.min(own.tokens(), share.tokens()),
            own.cost().min(share.cost()),
            share.currency());
    // The ID comes from the call, so a retry after a crash finds the same run.
    UUID runId = UUID.nameUUIDFromBytes(teamAsk.ask().callId().getBytes(StandardCharsets.UTF_8));
    String task = String.valueOf(teamAsk.ask().arguments().get("task"));
    ContentRef input =
        contentService.saveInput(
            master.tenantId(), runId, task, teamAsk.ask().hasReadOutsideText());
    return new RunPlan(
        master.caller(),
        runId,
        member.agentId(),
        member.liveVersion(),
        master.isTest() ? RunMode.TEST : member.mode(),
        master.isForUser(),
        input,
        budget,
        null,
        null,
        new RunPlan.Parent(master.runId(), master.agentId(), master.version(), master.depth() + 1),
        master.rehearsal(),
        null);
  }

  private void save(RunPlan plan, AgentSpec spec) {
    UUID tenantId = plan.tenantId();
    String title = StartRunService.titleOf(contentService.load(tenantId, plan.input()));
    RunRow run = RunRow.queued(plan, RunOrigin.TEAM, spec.name(), title);
    tenantSession.inTransaction(
        tenantId,
        () -> {
          if (runRepository.find(tenantId, plan.runId()).isEmpty()) {
            runRepository.save(tenantId, run);
          }
          if (!plan.isTest()) {
            runQueueRepository.addActive(tenantId, plan.runId(), plan.agentId());
          }
        });
  }
}
