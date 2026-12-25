package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.client.EvaluationStarter;
import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.repository.EvaluationRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Starts evaluations for the studio and reports how they are going. */
@Service
public class EvaluateVersionService {

  private static final int MOST_RUNS = 1_000;

  private final EvaluationRepository evaluationRepository;
  private final TenantSession tenantSession;
  private final EvaluationStarter evaluationStarter;

  public EvaluateVersionService(
      EvaluationRepository evaluationRepository,
      TenantSession tenantSession,
      EvaluationStarter evaluationStarter) {
    this.evaluationRepository = evaluationRepository;
    this.tenantSession = tenantSession;
    this.evaluationStarter = evaluationStarter;
  }

  public void start(Caller caller, EvaluationRequest request) {
    if (request.cases().size() * request.runsPerCase() > MOST_RUNS) {
      throw new InvalidRequestException("One evaluation can have at most " + MOST_RUNS + " runs");
    }
    tenantSession.inTransaction(
        caller.tenantId(), () -> evaluationRepository.save(caller.tenantId(), request));
    List<UUID> caseIds = request.cases().stream().map(TestCase::caseId).toList();
    Set<UUID> talks =
        request.cases().stream()
            .filter(testCase -> testCase.person() != null)
            .map(TestCase::caseId)
            .collect(Collectors.toSet());
    evaluationStarter.start(
        new EvaluationPlan(caller, request.evaluationId(), caseIds, request.runsPerCase(), talks));
  }

  public EvaluationReport report(Caller caller, UUID evaluationId) {
    return tenantSession
        .inTransaction(
            caller.tenantId(),
            () -> evaluationRepository.findReport(caller.tenantId(), evaluationId))
        .orElseThrow(() -> new NotFoundException("The evaluation"));
  }
}
