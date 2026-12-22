package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.repository.EvaluationRepository;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Creates the runs of an evaluation. They use prepared answers and never touch a business app. */
@Service
public class TestRunService {

  private final EvaluationRepository evaluationRepository;
  private final RunRepository runRepository;
  private final RunContentService contentService;
  private final FindAgentService findAgentService;
  private final TenantSession tenantSession;

  public TestRunService(
      EvaluationRepository evaluationRepository,
      RunRepository runRepository,
      RunContentService contentService,
      FindAgentService findAgentService,
      TenantSession tenantSession) {
    this.evaluationRepository = evaluationRepository;
    this.runRepository = runRepository;
    this.contentService = contentService;
    this.findAgentService = findAgentService;
    this.tenantSession = tenantSession;
  }

  public RunPlan prepare(EvaluationPlan plan, UUID caseId, int attempt) {
    UUID tenantId = plan.caller().tenantId();
    EvaluationRequest request =
        tenantSession
            .inTransaction(
                tenantId, () -> evaluationRepository.findRequest(tenantId, plan.evaluationId()))
            .orElseThrow(() -> new NotFoundException("The evaluation"));
    TestCase testCase = caseOf(request, caseId);
    AgentSpec spec = findAgentService.bundle(tenantId, request.agentId(), request.version()).spec();
    String key = plan.evaluationId() + ":" + caseId + ":" + attempt;
    UUID runId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    RunPlan run =
        new RunPlan(
            plan.caller(),
            runId,
            request.agentId(),
            request.version(),
            RunMode.TEST,
            false,
            contentService.saveInput(tenantId, runId, testCase.input(), true),
            RunBudget.from(spec.limits()),
            null,
            null,
            null,
            rehearsal(tenantId, runId, testCase, attempt),
            null);
    save(run, testCase, spec);
    return run;
  }

  static TestCase caseOf(EvaluationRequest request, UUID caseId) {
    return request.cases().stream()
        .filter(testCase -> testCase.caseId().equals(caseId))
        .findFirst()
        .orElseThrow(() -> new NotFoundException("The test case"));
  }

  private RunPlan.Rehearsal rehearsal(UUID tenantId, UUID runId, TestCase testCase, int attempt) {
    ContentRef answers = contentService.saveToolAnswers(tenantId, runId, testCase.toolAnswers());
    return new RunPlan.Rehearsal(answers, testCase.isApproved(), attempt);
  }

  private void save(RunPlan plan, TestCase testCase, AgentSpec spec) {
    UUID tenantId = plan.tenantId();
    RunRow run = RunRow.queued(plan, RunOrigin.TEST, spec.name(), testCase.name());
    tenantSession.inTransaction(
        tenantId,
        () -> {
          if (runRepository.find(tenantId, plan.runId()).isEmpty()) {
            runRepository.save(tenantId, run);
          }
        });
  }
}
