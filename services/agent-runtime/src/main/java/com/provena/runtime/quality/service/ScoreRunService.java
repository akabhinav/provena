package com.provena.runtime.quality.service;

import com.provena.contract.evaluation.MetricScore;
import com.provena.contract.knowledge.ScoreQuestion;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.quality.model.Evidence;
import com.provena.runtime.quality.repository.RunScoreRepository;
import com.provena.runtime.quality.rules.QualityRules;
import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.RunRow;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.run.service.RunStoryService;
import com.provena.spec.Metric;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets the AI judge measure a finished run, and saves what it says. */
@Service
public class ScoreRunService {

  private final RunScoreRepository runScoreRepository;
  private final RunStoryService runStoryService;
  private final RunContentService contentService;
  private final KnowledgeClient knowledgeClient;
  private final TenantSession tenantSession;

  public ScoreRunService(
      RunScoreRepository runScoreRepository,
      RunStoryService runStoryService,
      RunContentService contentService,
      KnowledgeClient knowledgeClient,
      TenantSession tenantSession) {
    this.runScoreRepository = runScoreRepository;
    this.runStoryService = runStoryService;
    this.contentService = contentService;
    this.knowledgeClient = knowledgeClient;
    this.tenantSession = tenantSession;
  }

  /** Measures a run that stands for itself. */
  public List<MetricScore> score(Caller caller, RunRow run, List<Metric> metrics) {
    UUID tenantId = caller.tenantId();
    if (run.answer() == null) {
      return List.of();
    }
    Evidence evidence =
        new Evidence(
            contentService.load(tenantId, run.input()),
            runStoryService.tell(tenantId, run.runId()),
            contentService.load(tenantId, run.answer()));
    return score(caller, run, evidence, metrics);
  }

  /** The judge is asked once for each run. If this is repeated, the saved scores count. */
  public List<MetricScore> score(
      Caller caller, RunRow run, Evidence evidence, List<Metric> metrics) {
    UUID tenantId = caller.tenantId();
    List<MetricScore> saved = scoresOf(tenantId, run.runId());
    List<ScoreQuestion.Asked> asked = QualityRules.questionsFor(metrics);
    if (!saved.isEmpty() || asked.isEmpty()) {
      return saved;
    }
    ScoreQuestion question =
        new ScoreQuestion(asked, evidence.input(), evidence.work(), evidence.answer());
    List<MetricScore> scores =
        QualityRules.scoresFrom(metrics, knowledgeClient.score(caller, question).scores());
    tenantSession.inTransaction(
        tenantId, () -> scores.forEach(score -> runScoreRepository.save(tenantId, run, score)));
    return scores;
  }

  public List<MetricScore> scoresOf(UUID tenantId, UUID runId) {
    return tenantSession.inTransaction(
        tenantId, () -> runScoreRepository.findOfRun(tenantId, runId));
  }
}
