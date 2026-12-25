package com.provena.runtime.evaluation.service;

import com.provena.contract.evaluation.MetricScore;
import com.provena.contract.evaluation.TestCase;
import com.provena.contract.knowledge.JudgeAnswer;
import com.provena.contract.knowledge.JudgeQuestion;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.evaluation.model.CheckedRun;
import com.provena.runtime.evaluation.model.ToolUse;
import com.provena.runtime.evaluation.rules.ScoreRules;
import com.provena.runtime.quality.rules.QualityRules;
import com.provena.runtime.quality.service.ScoreRunService;
import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.repository.RunRepository;
import com.provena.runtime.run.repository.StepRepository;
import com.provena.runtime.run.rules.TalkRules;
import com.provena.runtime.run.rules.TeamRules;
import com.provena.runtime.run.rules.ToolRoutes;
import com.provena.runtime.run.service.RunContentService;
import com.provena.spec.Metric;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Checks one test run: first with fixed checks, then with the AI judge. */
@Service
public class CheckRunService {

  private static final Logger log = LoggerFactory.getLogger(CheckRunService.class);

  private final StepRepository stepRepository;
  private final RunRepository runRepository;
  private final RunContentService contentService;
  private final KnowledgeClient knowledgeClient;
  private final ScoreRunService scoreRunService;
  private final TenantSession tenantSession;

  public CheckRunService(
      StepRepository stepRepository,
      RunRepository runRepository,
      RunContentService contentService,
      KnowledgeClient knowledgeClient,
      ScoreRunService scoreRunService,
      TenantSession tenantSession) {
    this.stepRepository = stepRepository;
    this.runRepository = runRepository;
    this.contentService = contentService;
    this.knowledgeClient = knowledgeClient;
    this.scoreRunService = scoreRunService;
    this.tenantSession = tenantSession;
  }

  public CheckedRun check(
      Caller caller, TestCase testCase, RunResult result, List<Metric> metrics) {
    List<MetricScore> scores = scoresOf(caller, result, metrics);
    List<String> problems = new ArrayList<>(problemsIn(caller, testCase, result));
    problems.addAll(QualityRules.problemsIn(scores));
    return new CheckedRun(problems, scores);
  }

  /** If people only watch the scores, a judge that does not answer must not hold up a release. */
  private List<MetricScore> scoresOf(Caller caller, RunResult result, List<Metric> metrics) {
    if (result.status() != RunStatus.FINISHED) {
      return List.of();
    }
    UUID tenantId = caller.tenantId();
    RunRow run =
        tenantSession
            .inTransaction(tenantId, () -> runRepository.find(tenantId, result.runId()))
            .orElseThrow(() -> new NotFoundException("The run"));
    try {
      return scoreRunService.score(caller, run, metrics);
    } catch (RemoteCallException failure) {
      if (metrics.stream().anyMatch(metric -> metric.minScore() != null)) {
        throw failure;
      }
      log.warn("The judge gave no scores for the run {}", result.runId(), failure);
      return List.of();
    }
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
