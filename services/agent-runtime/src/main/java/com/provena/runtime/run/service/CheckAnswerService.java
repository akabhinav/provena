package com.provena.runtime.run.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Payer;
import com.provena.runtime.run.client.ModelGatewayClient;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.rules.AnswerCheckRules;
import com.provena.spec.AgentBundle;
import com.provena.spec.ModelTier;
import com.provena.spec.SpecJson;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Lets a second model read an answer before a person does. The run pays for it. */
@Service
public class CheckAnswerService {

  private static final int LONGEST_VERDICT = 500;

  /** A check needs a little even if the answer has used up the run. */
  private static final long FEWEST_TOKENS = 4_000;

  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final ModelGatewayClient modelGatewayClient;

  public CheckAnswerService(
      RunContentService contentService,
      RecordStepService recordStepService,
      ModelGatewayClient modelGatewayClient) {
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.modelGatewayClient = modelGatewayClient;
  }

  /** Gives the same step back, or one with a problem that the agent has to repair. */
  public ModelStep check(ModelAsk ask, AgentBundle bundle, ModelStep step) {
    boolean isReady = step.answer() != null && step.problem() == null && ask.prompt() == null;
    if (!isReady || !bundle.spec().guardrails().checksAnswers()) {
      return step;
    }
    RunPlan plan = ask.plan();
    Instant started = Instant.now();
    List<ChatMessage> messages =
        AnswerCheckRules.messagesFor(
            bundle,
            contentService.load(plan.tenantId(), plan.input()),
            contentService.load(plan.tenantId(), step.answer()));
    CompletionResponse response =
        modelGatewayClient.complete(plan.caller(), requestFor(ask, step, messages));
    String problem = AnswerCheckRules.problemIn(response).orElse(null);
    record(ask, new Check(messages, response, problem, Duration.between(started, Instant.now())));
    return new ModelStep(
        step.message(),
        step.answer(),
        step.text(),
        step.toolRequests(),
        step.stop(),
        problem == null ? null : AnswerCheckRules.repairOf(problem),
        AnswerCheckRules.sum(step.usage(), response.usage()),
        step.fields());
  }

  private CompletionRequest requestFor(ModelAsk ask, ModelStep step, List<ChatMessage> messages) {
    RunPlan plan = ask.plan();
    long used = ask.progress().tokens() + step.usage().totalTokens();
    return new CompletionRequest(
        new Payer(
            plan.agentId(),
            plan.version(),
            plan.runId(),
            Math.max(FEWEST_TOKENS, plan.budget().tokens() - used)),
        plan.isTest() ? CompletionRequest.Purpose.TEST : CompletionRequest.Purpose.LIVE,
        ModelTier.FAST,
        ModelTier.BALANCED,
        messages,
        List.of(AnswerCheckRules.offer()),
        AnswerCheckRules.TOOL,
        LONGEST_VERDICT,
        plan.budget().currency(),
        0);
  }

  private void record(ModelAsk ask, Check check) {
    RunPlan plan = ask.plan();
    String key = ask.stepKey() + "-check";
    String verdict = check.problem() == null ? "The answer may go out" : check.problem();
    recordStepService.record(
        plan.tenantId(),
        new StepRow(
            plan.runId(),
            key,
            StepSummary.StepKind.MODEL,
            "Checked the answer",
            check.problem() == null ? "finished" : "needs repair",
            contentService.saveText(plan, key + "-input", SpecJson.write(check.messages())),
            contentService.saveText(plan, key, verdict),
            check.response().usage().totalTokens(),
            check.response().usage().cost(),
            check.time().toMillis()));
  }

  private record Check(
      List<ChatMessage> messages,
      CompletionResponse response,
      @Nullable String problem,
      Duration time) {}
}
