package com.provena.runtime.trial.service;

import com.provena.contract.knowledge.JudgeAnswer;
import com.provena.contract.knowledge.JudgeQuestion;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.tenant.TenantSession;
import com.provena.runtime.run.client.KnowledgeClient;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.repository.StepRepository;
import com.provena.runtime.run.service.RunContentService;
import com.provena.runtime.trial.model.TrialAction;
import com.provena.runtime.trial.model.TrialCaseRow;
import com.provena.runtime.trial.model.Verdict;
import com.provena.runtime.trial.repository.TrialRepository;
import com.provena.runtime.trial.rules.TrialRules;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets the judge compare what the agent would have done with what people did. */
@Service
public class CompareTrialService {

  private final TrialRepository trialRepository;
  private final StepRepository stepRepository;
  private final RunContentService contentService;
  private final KnowledgeClient knowledgeClient;
  private final TenantSession tenantSession;

  public CompareTrialService(
      TrialRepository trialRepository,
      StepRepository stepRepository,
      RunContentService contentService,
      KnowledgeClient knowledgeClient,
      TenantSession tenantSession) {
    this.trialRepository = trialRepository;
    this.stepRepository = stepRepository;
    this.contentService = contentService;
    this.knowledgeClient = knowledgeClient;
    this.tenantSession = tenantSession;
  }

  /** A run that did not finish has decided nothing, so there is nothing to compare. */
  public void compare(RunPlan plan, RunResult result) {
    UUID tenantId = plan.tenantId();
    Optional<TrialCaseRow> oldCase =
        tenantSession.inTransaction(
            tenantId, () -> trialRepository.findCase(tenantId, plan.runId()));
    if (oldCase.isEmpty() || result.status() != RunStatus.FINISHED || result.answer() == null) {
      return;
    }
    String work =
        TrialRules.workOf(
            contentService.load(tenantId, result.answer()), actionsOf(tenantId, plan.runId()));
    JudgeQuestion question =
        new JudgeQuestion(
            TrialRules.ruleFor(contentService.load(tenantId, oldCase.get().peopleDid())),
            contentService.load(tenantId, plan.input()),
            work);
    JudgeAnswer answer = knowledgeClient.judge(plan.caller(), question);
    Verdict verdict = answer.isRight() ? Verdict.SAME : Verdict.DIFFERENT;
    tenantSession.inTransaction(
        tenantId,
        () -> trialRepository.saveVerdictOfJudge(tenantId, plan.runId(), verdict, answer.reason()));
  }

  /** What the agent and its team would have done. */
  List<TrialAction> actionsOf(UUID tenantId, UUID runId) {
    return tenantSession
        .inTransaction(tenantId, () -> stepRepository.findRowsOfTeam(tenantId, runId))
        .stream()
        .filter(step -> TrialRules.isAction(step.status()) && step.input() != null)
        .map(step ->
            new TrialAction(
                step.title(),
                SpecJson.readValues(contentService.load(tenantId, step.input())),
                ToolOutcome.WOULD_ASK.equals(step.status())))
        .toList();
  }
}
