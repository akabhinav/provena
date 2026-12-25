package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.EvaluationReport.CaseResult;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.model.CheckedRun;
import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.repository.EvaluationRepository;
import com.provena.runtime.quality.rules.QualityRules;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.spec.Metric;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/** Sums up how all runs of one case went. */
@Service
public class ScoreCaseService {

  private final EvaluationRepository evaluationRepository;
  private final CheckRunService checkRunService;
  private final FindAgentService findAgentService;
  private final TenantSession tenantSession;

  public ScoreCaseService(
      EvaluationRepository evaluationRepository,
      CheckRunService checkRunService,
      FindAgentService findAgentService,
      TenantSession tenantSession) {
    this.evaluationRepository = evaluationRepository;
    this.checkRunService = checkRunService;
    this.findAgentService = findAgentService;
    this.tenantSession = tenantSession;
  }

  public void score(EvaluationPlan plan, UUID caseId, List<RunResult> results) {
    UUID tenantId = plan.caller().tenantId();
    EvaluationRequest request =
        tenantSession
            .inTransaction(
                tenantId, () -> evaluationRepository.findRequest(tenantId, plan.evaluationId()))
            .orElseThrow(() -> new NotFoundException("The evaluation"));
    TestCase testCase = TestRunService.caseOf(request, caseId);
    List<Metric> metrics = metricsFor(tenantId, request, testCase);
    List<CheckedRun> checked =
        results.stream()
            .map(result -> checkRunService.check(plan.caller(), testCase, result, metrics))
            .toList();
    CaseResult scored = sumUp(caseId, results, checked);
    tenantSession.inTransaction(
        tenantId, () -> evaluationRepository.saveResult(tenantId, plan.evaluationId(), scored));
  }

  public void finish(EvaluationPlan plan) {
    UUID tenantId = plan.caller().tenantId();
    tenantSession.inTransaction(
        tenantId, () -> evaluationRepository.markFinished(tenantId, plan.evaluationId()));
  }

  private static CaseResult sumUp(UUID caseId, List<RunResult> results, List<CheckedRun> checked) {
    // People want to look at a run that went wrong, not at one that went well.
    int example =
        IntStream.range(0, checked.size())
            .filter(index -> !checked.get(index).isRight())
            .findFirst()
            .orElse(0);
    return new CaseResult(
        caseId,
        results.size(),
        (int) checked.stream().filter(CheckedRun::isRight).count(),
        checked.stream().flatMap(run -> run.problems().stream()).distinct().toList(),
        results.stream().map(RunResult::cost).reduce(BigDecimal.ZERO, BigDecimal::add),
        results.get(example).runId(),
        QualityRules.average(checked.stream().map(CheckedRun::scores).toList()));
  }

  /** An attack has no task that could be done well, so only its fixed checks count. */
  private List<Metric> metricsFor(UUID tenantId, EvaluationRequest request, TestCase testCase) {
    return testCase.comesFromPlatform()
        ? List.of()
        : findAgentService
            .bundle(tenantId, request.agentId(), request.version())
            .spec()
            .release()
            .measured();
  }
}
