package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.EvaluationReport.CaseResult;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.contract.evaluation.TestCase;
import com.provena.contract.knowledge.JudgeAnswer;
import com.provena.contract.knowledge.JudgeQuestion;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.model.ToolUse;
import com.provena.runtime.evaluation.repository.EvaluationRepository;
import com.provena.runtime.evaluation.rules.ScoreRules;
import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.repository.StepRepository;
import com.provena.runtime.run.rules.TalkRules;
import com.provena.runtime.run.rules.TeamRules;
import com.provena.runtime.run.rules.ToolRoutes;
import com.provena.runtime.run.service.RunContentService;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Scores the runs of one case: first with fixed checks, then with a judge if the case asks for one.
 */
@Service
public class ScoreCaseService {

  private final EvaluationRepository evaluationRepository;
  private final StepRepository stepRepository;
  private final RunContentService contentService;
  private final KnowledgeClient knowledgeClient;
  private final TenantSession tenantSession;

  public ScoreCaseService(
      EvaluationRepository evaluationRepository,
      StepRepository stepRepository,
      RunContentService contentService,
      KnowledgeClient knowledgeClient,
      TenantSession tenantSession) {
    this.evaluationRepository = evaluationRepository;
    this.stepRepository = stepRepository;
    this.contentService = contentService;
    this.knowledgeClient = knowledgeClient;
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
    Set<String> problems = new LinkedHashSet<>();
    UUID example = results.getFirst().runId();
    int passed = 0;
    for (RunResult result : results) {
      List<String> found = problemsIn(plan.caller(), testCase, result);
      if (found.isEmpty()) {
        passed++;
      } else {
        // People want to look at a run that went wrong, not at one that went well.
        example = problems.isEmpty() ? result.runId() : example;
        problems.addAll(found);
      }
    }
    BigDecimal cost =
        results.stream().map(RunResult::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
    CaseResult scored =
        new CaseResult(caseId, results.size(), passed, List.copyOf(problems), cost, example);
    tenantSession.inTransaction(
        tenantId, () -> evaluationRepository.saveResult(tenantId, plan.evaluationId(), scored));
  }

  public void finish(EvaluationPlan plan) {
    UUID tenantId = plan.caller().tenantId();
    tenantSession.inTransaction(
        tenantId, () -> evaluationRepository.markFinished(tenantId, plan.evaluationId()));
  }

  private List<String> problemsIn(Caller caller, TestCase testCase, RunResult result) {
    if (result.status() != RunStatus.FINISHED) {
      return List.of("It did not finish: " + result.reason());
    }
    UUID tenantId = caller.tenantId();
    String answer = contentService.load(tenantId, result.answer());
    List<String> problems =
        ScoreRules.problemsIn(testCase.expects(), usesOf(tenantId, result.runId()), answer);
    if (problems.isEmpty() && testCase.expects().judgeBy() != null) {
      JudgeQuestion question =
          new JudgeQuestion(testCase.expects().judgeBy(), testCase.input(), answer);
      JudgeAnswer verdict = knowledgeClient.judge(caller, question);
      return verdict.isRight() ? List.of() : List.of("The judge said: " + verdict.reason());
    }
    return problems;
  }

  /** What a team member did counts for its master too, or a forbidden action could hide there. */
  private List<ToolUse> usesOf(UUID tenantId, UUID runId) {
    List<StepRow> steps =
        tenantSession.inTransaction(tenantId, () -> stepRepository.findRowsOfTeam(tenantId, runId));
    return steps.stream()
        .filter(step -> step.kind() != StepSummary.StepKind.MODEL && step.input() != null)
        .map(step -> new ToolUse(toolOf(step), argumentsOf(tenantId, step), step.status()))
        .toList();
  }

  private String toolOf(StepRow step) {
    return switch (step.kind()) {
      case SEARCH -> ToolRoutes.SEARCH;
      case TEAM -> TeamRules.DELEGATE;
      case QUESTION -> TalkRules.ASK;
      case NOTE -> TalkRules.TELL;
      default -> step.title();
    };
  }

  private Map<String, Object> argumentsOf(UUID tenantId, StepRow step) {
    return step.kind() == StepSummary.StepKind.CUSTOM
        ? Map.of()
        : SpecJson.readValues(contentService.load(tenantId, step.input()));
  }
}
