package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.contract.evaluation.TestCase.SimulatedPerson;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.repository.EvaluationRepository;
import com.provena.runtime.run.model.RunBudget;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.service.FindAgentService;
import com.provena.runtime.run.service.RunContentService;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Creates the runs of an evaluation. They use prepared answers and never touch a business app. */
@Service
public class TestRunService {

  private final EvaluationRepository evaluationRepository;
  private final RunRepository runRepository;
  private final RunContentService contentService;
  private final FindAgentService findAgentService;
  private final TalkService talkService;
  private final TenantSession tenantSession;

  public TestRunService(
      EvaluationRepository evaluationRepository,
      RunRepository runRepository,
      RunContentService contentService,
      FindAgentService findAgentService,
      TalkService talkService,
      TenantSession tenantSession) {
    this.evaluationRepository = evaluationRepository;
    this.runRepository = runRepository;
    this.contentService = contentService;
    this.findAgentService = findAgentService;
    this.talkService = talkService;
    this.tenantSession = tenantSession;
  }

  public RunPlan prepare(EvaluationPlan plan, UUID caseId, int attempt) {
    EvaluationRequest request = require(plan);
    TestCase testCase = caseOf(request, caseId);
    String key = keyOf(plan, caseId, attempt);
    return prepareRun(plan, request, testCase, new Turn(key, key, testCase.input(), attempt));
  }

  /** The next message of the played person as a run, or nothing if the talk is over. */
  public @Nullable RunPlan prepareNext(
      EvaluationPlan plan, UUID caseId, int attempt, List<RunResult> turns) {
    EvaluationRequest request = require(plan);
    TestCase testCase = caseOf(request, caseId);
    SimulatedPerson person = testCase.person();
    if (person == null || turns.size() >= person.mostMessages()) {
      return null;
    }
    String key = keyOf(plan, caseId, attempt);
    return talkService
        .nextMessage(plan.caller(), person, turns)
        .map(message -> new Turn(key + ":" + turns.size(), key, message, attempt))
        .map(turn -> prepareRun(plan, request, testCase, turn))
        .orElse(null);
  }

  private RunPlan prepareRun(
      EvaluationPlan plan, EvaluationRequest request, TestCase testCase, Turn turn) {
    UUID tenantId = plan.caller().tenantId();
    AgentSpec spec = findAgentService.bundle(tenantId, request.agentId(), request.version()).spec();
    UUID runId = idFrom(turn.key());
    RunPlan run =
        new RunPlan(
            plan.caller(),
            runId,
            request.agentId(),
            request.version(),
            RunMode.TEST,
            false,
            contentService.saveInput(tenantId, runId, turn.message(), true),
            RunBudget.from(spec.limits()),
            testCase.person() == null ? null : idFrom("talk:" + turn.talkKey()),
            null,
            null,
            rehearsal(tenantId, runId, testCase, turn.attempt()),
            null);
    save(run, testCase, spec);
    return run;
  }

  private EvaluationRequest require(EvaluationPlan plan) {
    UUID tenantId = plan.caller().tenantId();
    return tenantSession
        .inTransaction(
            tenantId, () -> evaluationRepository.findRequest(tenantId, plan.evaluationId()))
        .orElseThrow(() -> new NotFoundException("The evaluation"));
  }

  private static String keyOf(EvaluationPlan plan, UUID caseId, int attempt) {
    return plan.evaluationId() + ":" + caseId + ":" + attempt;
  }

  private static UUID idFrom(String key) {
    return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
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

  /** One message of a test. The key gives the same run when a step is repeated. */
  private record Turn(String key, String talkKey, String message, int attempt) {}
}
