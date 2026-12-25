package com.provena.runtime.trial.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.StartedRun;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.run.service.StartRunService;
import com.provena.runtime.trial.model.NewTrial;
import com.provena.runtime.trial.model.NewTrial.OldCase;
import com.provena.runtime.trial.model.TrialCaseRow;
import com.provena.runtime.trial.model.TrialRow;
import com.provena.runtime.trial.repository.TrialRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Starts a trial. Each old case becomes a run that reads the real apps and changes nothing. */
@Service
public class StartTrialService {

  private final FindAgentService findAgentService;
  private final StartRunService startRunService;
  private final RunContentService contentService;
  private final TrialRepository trialRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public StartTrialService(
      FindAgentService findAgentService,
      StartRunService startRunService,
      RunContentService contentService,
      TrialRepository trialRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.findAgentService = findAgentService;
    this.startRunService = startRunService;
    this.contentService = contentService;
    this.trialRepository = trialRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public TrialRow start(Caller caller, UUID agentId, NewTrial request) {
    RoleRules.requireAny(caller, Roles.BUILDER, Roles.MANAGER, Roles.ADMIN);
    Deployment live = findAgentService.requireLive(caller.tenantId(), agentId);
    TrialRow trial =
        new TrialRow(
            UUID.randomUUID(),
            agentId,
            live.liveVersion(),
            request.name().strip(),
            caller.name(),
            Instant.now());
    // All cases start together or none does, so nobody looks at half a trial.
    tenantSession.inTransaction(caller.tenantId(), () -> save(caller, trial, request.cases()));
    return trial;
  }

  private void save(Caller caller, TrialRow trial, List<OldCase> cases) {
    trialRepository.save(caller.tenantId(), trial);
    for (int position = 0; position < cases.size(); position++) {
      saveCase(caller, trial, position, cases.get(position));
    }
    auditRepository.add(
        caller, "trial.start", trial.agentId().toString(), Map.of("cases", cases.size()));
  }

  private void saveCase(Caller caller, TrialRow trial, int position, OldCase oldCase) {
    NewRun run =
        new NewRun(
            trial.agentId(),
            RunOrigin.TRIAL,
            "trial:" + trial.trialId() + ":" + position,
            oldCase.input(),
            true,
            // The agent reads real data, so a trial never shows more than its starter may see.
            true,
            null,
            null);
    StartedRun started = startRunService.start(caller, run);
    ContentRef peopleDid =
        contentService.saveWhatPeopleDid(caller.tenantId(), started.runId(), oldCase.peopleDid());
    trialRepository.saveCase(
        caller.tenantId(),
        new TrialCaseRow(trial.trialId(), started.runId(), position, peopleDid, null, null, null));
  }
}
