package com.provena.runtime.trial.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunSummary;
import com.provena.runtime.run.service.ReadRunsService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.trial.model.TrialCaseRow;
import com.provena.runtime.trial.model.TrialCaseView;
import com.provena.runtime.trial.model.TrialRow;
import com.provena.runtime.trial.model.TrialView;
import com.provena.runtime.trial.model.Verdict;
import com.provena.runtime.trial.repository.TrialRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Shows trials, and lets a person say who was right. */
@Service
public class ReadTrialsService {

  private static final int MOST_TRIALS = 50;

  private final TrialRepository trialRepository;
  private final ReadRunsService readRunsService;
  private final CompareTrialService compareTrialService;
  private final RunContentService contentService;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public ReadTrialsService(
      TrialRepository trialRepository,
      ReadRunsService readRunsService,
      CompareTrialService compareTrialService,
      RunContentService contentService,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.trialRepository = trialRepository;
    this.readRunsService = readRunsService;
    this.compareTrialService = compareTrialService;
    this.contentService = contentService;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public List<TrialRow> list(Caller caller, UUID agentId) {
    requireRole(caller);
    UUID tenantId = caller.tenantId();
    return tenantSession.inTransaction(
        tenantId, () -> trialRepository.findAll(tenantId, agentId, MOST_TRIALS));
  }

  public TrialView read(Caller caller, UUID trialId) {
    requireRole(caller);
    UUID tenantId = caller.tenantId();
    TrialRow trial =
        tenantSession
            .inTransaction(tenantId, () -> trialRepository.find(tenantId, trialId))
            .orElseThrow(() -> new NotFoundException("The trial"));
    List<TrialCaseRow> cases =
        tenantSession.inTransaction(tenantId, () -> trialRepository.findCases(tenantId, trialId));
    return new TrialView(trial, cases.stream().map(one -> toView(caller, one)).toList());
  }

  public void decide(Caller caller, UUID runId, Verdict verdict) {
    requireRole(caller);
    UUID tenantId = caller.tenantId();
    tenantSession.inTransaction(
        tenantId,
        () -> {
          trialRepository
              .findCase(tenantId, runId)
              .orElseThrow(() -> new NotFoundException("The case"));
          trialRepository.saveVerdictOfPerson(tenantId, runId, verdict, caller.name());
          auditRepository.add(
              caller, "trial.decide", runId.toString(), Map.of("verdict", verdict.name()));
        });
  }

  private TrialCaseView toView(Caller caller, TrialCaseRow oldCase) {
    UUID tenantId = caller.tenantId();
    RunRow run = readRunsService.requireVisible(caller, oldCase.runId());
    return new TrialCaseView(
        RunSummary.of(run),
        contentService.load(tenantId, run.input()),
        contentService.load(tenantId, oldCase.peopleDid()),
        run.answer() == null ? null : contentService.load(tenantId, run.answer()),
        compareTrialService.actionsOf(tenantId, run.runId()),
        oldCase.verdict(),
        oldCase.reason(),
        oldCase.decidedBy());
  }

  private void requireRole(Caller caller) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
  }
}
