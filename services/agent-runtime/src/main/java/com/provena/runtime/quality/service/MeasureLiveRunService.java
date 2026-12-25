package com.provena.runtime.quality.service;

import com.provena.contract.evaluation.MetricScore;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.quality.model.LiveCheck;
import com.provena.runtime.quality.repository.LiveCheckRepository;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.spec.Metric;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets the judge measure some of the real runs. */
@Service
public class MeasureLiveRunService {

  private final LiveCheckRepository liveCheckRepository;
  private final RunRepository runRepository;
  private final FindAgentService findAgentService;
  private final ScoreRunService scoreRunService;
  private final QualityAlertService qualityAlertService;
  private final TenantSession tenantSession;

  public MeasureLiveRunService(
      LiveCheckRepository liveCheckRepository,
      RunRepository runRepository,
      FindAgentService findAgentService,
      ScoreRunService scoreRunService,
      QualityAlertService qualityAlertService,
      TenantSession tenantSession) {
    this.liveCheckRepository = liveCheckRepository;
    this.runRepository = runRepository;
    this.findAgentService = findAgentService;
    this.scoreRunService = scoreRunService;
    this.qualityAlertService = qualityAlertService;
    this.tenantSession = tenantSession;
  }

  /** The version that did the work says what is measured. */
  public void measure(RunPlan plan, RunResult result) {
    UUID tenantId = plan.tenantId();
    LiveCheck check =
        tenantSession.inTransaction(
            tenantId, () -> liveCheckRepository.find(tenantId, plan.agentId()));
    if (result.status() != RunStatus.FINISHED || !check.takes(plan.runId())) {
      return;
    }
    RunRow run =
        tenantSession
            .inTransaction(tenantId, () -> runRepository.find(tenantId, plan.runId()))
            .orElseThrow(() -> new NotFoundException("The run"));
    List<Metric> metrics = findAgentService.bundleOf(plan).spec().release().measured();
    List<MetricScore> scores = scoreRunService.score(plan.caller(), run, metrics);
    if (!scores.isEmpty()) {
      qualityAlertService.look(tenantId, run, check);
    }
  }
}
