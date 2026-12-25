package com.provena.runtime.run.service;

import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.model.AgentStats;
import com.provena.runtime.run.model.RunDetails;
import com.provena.runtime.run.model.RunFilter;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunSummary;
import com.provena.runtime.run.model.StepContent;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.TalkTurn;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.repository.RunStatsRepository;
import com.provena.runtime.run.repository.StepRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Shows runs. People see their own; builders, managers and admins see all runs of their company.
 */
@Service
public class ReadRunsService {

  private static final int MOST_ROWS = 200;

  private final RunRepository runRepository;
  private final StepRepository stepRepository;
  private final RunStatsRepository runStatsRepository;
  private final RunContentService contentService;
  private final TenantSession tenantSession;

  public ReadRunsService(
      RunRepository runRepository,
      StepRepository stepRepository,
      RunStatsRepository runStatsRepository,
      RunContentService contentService,
      TenantSession tenantSession) {
    this.runRepository = runRepository;
    this.stepRepository = stepRepository;
    this.runStatsRepository = runStatsRepository;
    this.contentService = contentService;
    this.tenantSession = tenantSession;
  }

  public List<RunSummary> list(Caller caller, RunFilter filter) {
    RunFilter allowed =
        new RunFilter(
            filter.agentId(),
            filter.status(),
            filter.conversationId(),
            seesAll(caller) ? filter.startedBy() : caller.userId(),
            filter.before(),
            Math.clamp(filter.limit(), 1, MOST_ROWS));
    return tenantSession
        .inTransaction(caller.tenantId(), () -> runRepository.findAll(caller.tenantId(), allowed))
        .stream()
        .map(RunSummary::of)
        .toList();
  }

  public RunRow requireVisible(Caller caller, UUID runId) {
    UUID tenantId = caller.tenantId();
    return tenantSession
        .inTransaction(tenantId, () -> runRepository.find(tenantId, runId))
        .filter(run -> seesAll(caller) || run.startedBy().userId().equals(caller.userId()))
        .orElseThrow(() -> new NotFoundException("The run"));
  }

  public RunDetails read(Caller caller, UUID runId) {
    UUID tenantId = caller.tenantId();
    RunRow run = requireVisible(caller, runId);
    List<StepSummary> steps =
        tenantSession.inTransaction(tenantId, () -> stepRepository.findAll(tenantId, runId));
    List<RunRow> teamRuns =
        tenantSession.inTransaction(tenantId, () -> runRepository.findTeamRuns(tenantId, runId));
    return new RunDetails(
        RunSummary.of(run),
        contentService.load(tenantId, run.input()),
        run.answer() == null ? null : contentService.load(tenantId, run.answer()),
        steps,
        teamRuns.stream().map(RunSummary::of).toList());
  }

  /** The turns before this run. A single task has none. */
  public List<TalkTurn> readEarlierTurns(Caller caller, UUID runId) {
    UUID tenantId = caller.tenantId();
    RunRow run = requireVisible(caller, runId);
    if (run.conversationId() == null) {
      return List.of();
    }
    return tenantSession
        .inTransaction(tenantId, () -> runRepository.findEarlierTurns(tenantId, run))
        .stream()
        .map(turn ->
            new TalkTurn(
                turn.runId(),
                contentService.load(tenantId, turn.input()),
                textOf(tenantId, turn.answer())))
        .toList();
  }

  public StepContent readStep(Caller caller, UUID runId, String key) {
    requireVisible(caller, runId);
    StepRow step =
        rowsOf(caller.tenantId(), runId).stream()
            .filter(row -> row.key().equals(key))
            .findFirst()
            .orElseThrow(() -> new NotFoundException("The step"));
    return new StepContent(
        textOf(caller.tenantId(), step.input()), textOf(caller.tenantId(), step.output()));
  }

  public List<AgentStats> countByDay(Caller caller, int days) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    Instant from = Instant.now().minus(Duration.ofDays(Math.clamp(days, 1, 90)));
    return tenantSession.inTransaction(
        caller.tenantId(), () -> runStatsRepository.countByDay(caller.tenantId(), from));
  }

  List<StepRow> rowsOf(UUID tenantId, UUID runId) {
    return tenantSession.inTransaction(tenantId, () -> stepRepository.findRows(tenantId, runId));
  }

  private @Nullable String textOf(UUID tenantId, @Nullable ContentRef ref) {
    return ref == null ? null : contentService.load(tenantId, ref);
  }

  private boolean seesAll(Caller caller) {
    return caller.hasRole(Roles.BUILDER)
        || caller.hasRole(Roles.MANAGER)
        || caller.hasRole(Roles.ADMIN);
  }
}
