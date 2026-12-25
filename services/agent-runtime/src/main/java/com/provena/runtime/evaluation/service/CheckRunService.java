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
import com.provena.runtime.evaluation.model.Talk;
import com.provena.runtime.evaluation.model.ToolUse;
import com.provena.runtime.evaluation.rules.ScoreRules;
import com.provena.runtime.quality.model.Evidence;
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
import com.provena.runtime.run.service.RunStoryService;
import com.provena.spec.Metric;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Checks one test run: first with fixed checks, then with the AI judge. */
@Service
public class CheckRunService {

  private static final Logger log = LoggerFactory.getLogger(CheckRunService.class);

  private final StepRepository stepRepository;
  private final RunRepository runRepository;
  private final TalkService talkService;
  private final RunStoryService runStoryService;
  private final RunContentService contentService;
  private final KnowledgeClient knowledgeClient;
  private final ScoreRunService scoreRunService;
  private final TenantSession tenantSession;

  public CheckRunService(
      StepRepository stepRepository,
      RunRepository runRepository,
      TalkService talkService,
      RunStoryService runStoryService,
      RunContentService contentService,
      KnowledgeClient knowledgeClient,
      ScoreRunService scoreRunService,
      TenantSession tenantSession) {
    this.stepRepository = stepRepository;
    this.runRepository = runRepository;
    this.talkService = talkService;
    this.runStoryService = runStoryService;
    this.contentService = contentService;
    this.knowledgeClient = knowledgeClient;
    this.scoreRunService = scoreRunService;
    this.tenantSession = tenantSession;
  }

  /** A talk of several turns is checked as one piece of work. */
  public CheckedRun check(
      Caller caller, TestCase testCase, List<RunResult> turns, List<Metric> metrics) {
    Optional<RunResult> unfinished =
        turns.stream().filter(turn -> turn.status() != RunStatus.FINISHED).findFirst();
    if (unfinished.isPresent()) {
      return new CheckedRun(List.of("It did not finish: " + unfinished.get().reason()), List.of());
    }
    Talk talk = talkService.read(caller.tenantId(), turns);
    List<MetricScore> scores = scoresOf(caller, turns, talk, metrics);
    List<String> problems = new ArrayList<>(problemsIn(caller, testCase, turns, talk));
    problems.addAll(QualityRules.problemsIn(scores));
    return new CheckedRun(problems, scores);
  }

  /** If people only watch the scores, a judge that does not answer must not hold up a release. */
  private List<MetricScore> scoresOf(
      Caller caller, List<RunResult> turns, Talk talk, List<Metric> metrics) {
    UUID tenantId = caller.tenantId();
    UUID runId = turns.getLast().runId();
    RunRow run =
        tenantSession
            .inTransaction(tenantId, () -> runRepository.find(tenantId, runId))
            .orElseThrow(() -> new NotFoundException("The run"));
    String work =
        turns.stream()
            .map(turn -> runStoryService.tell(tenantId, turn.runId()))
            .collect(Collectors.joining("\n"));
    try {
      return scoreRunService.score(
          caller, run, new Evidence(talk.input(), work, talk.forJudge()), metrics);
    } catch (RemoteCallException failure) {
      if (metrics.stream().anyMatch(metric -> metric.minScore() != null)) {
        throw failure;
      }
      log.warn("The judge gave no scores for the run {}", runId, failure);
      return List.of();
    }
  }

  private List<String> problemsIn(
      Caller caller, TestCase testCase, List<RunResult> turns, Talk talk) {
    List<ToolUse> uses =
        turns.stream().flatMap(turn -> usesOf(caller.tenantId(), turn.runId()).stream()).toList();
    List<String> problems = ScoreRules.problemsIn(testCase.expects(), uses, talk.answers());
    String rule = ScoreRules.judgeRuleOf(testCase);
    if (!problems.isEmpty() || rule == null) {
      return problems;
    }
    JudgeAnswer verdict =
        knowledgeClient.judge(caller, new JudgeQuestion(rule, talk.input(), talk.forJudge()));
    return verdict.isRight() ? List.of() : List.of("The judge said: " + verdict.reason());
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
