package com.provena.runtime.run.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Payer;
import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.client.ModelGatewayClient;
import com.provena.runtime.run.client.RunTracer;
import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.rules.ContextRules;
import com.provena.runtime.run.rules.DraftRules;
import com.provena.runtime.run.rules.NamedFields;
import com.provena.runtime.run.rules.OutputRules;
import com.provena.runtime.run.rules.PromptRules;
import com.provena.runtime.run.rules.TalkRules;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Builds the prompt, asks the model, and checks what it says before anybody else sees it. */
@Service
public class AskModelService {

  private static final int LONGEST_ANSWER = 8_000;
  private static final int SHORTEST_ANSWER = 256;

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final ModelGatewayClient modelGatewayClient;
  private final ShowDraftService showDraftService;
  private final CheckAnswerService checkAnswerService;
  private final RunTracer tracer;

  public AskModelService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      ModelGatewayClient modelGatewayClient,
      ShowDraftService showDraftService,
      CheckAnswerService checkAnswerService,
      RunTracer tracer) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.modelGatewayClient = modelGatewayClient;
    this.showDraftService = showDraftService;
    this.checkAnswerService = checkAnswerService;
    this.tracer = tracer;
  }

  public ModelStep ask(ModelAsk ask) {
    AgentBundle bundle = findAgentService.bundleOf(ask.plan());
    List<ChatMessage> messages = messagesFor(ask, bundle);
    Instant started = Instant.now();
    Span span = tracer.open(ask.plan(), "model");
    CompletionResponse response;
    try {
      response = complete(ask, bundle.spec(), requestFor(ask, bundle, messages));
    } catch (RuntimeException failure) {
      span.setStatus(StatusCode.ERROR).end();
      throw failure;
    }
    tracer.closeModel(span, response);
    ModelStep step = toStep(ask, bundle.spec(), messages, response);
    // Replay must show exactly what the model saw, and the prompt text changes with our releases.
    ContentRef seen =
        contentService.saveText(ask.plan(), ask.stepKey() + "-input", SpecJson.write(messages));
    record(ask, seen, step, Duration.between(started, Instant.now()));
    return checkAnswerService.check(ask, bundle, step);
  }

  private CompletionResponse complete(ModelAsk ask, AgentSpec spec, CompletionRequest request) {
    return DraftRules.mayShow(ask, spec)
        ? modelGatewayClient.complete(
            ask.plan().caller(), request, showDraftService.open(ask, spec))
        : modelGatewayClient.complete(ask.plan().caller(), request);
  }

  private List<ChatMessage> messagesFor(ModelAsk ask, AgentBundle bundle) {
    List<ChatMessage> messages = new ArrayList<>();
    RunMode mode = ask.plan().mode();
    String system =
        ask.prompt() == null
            ? PromptRules.systemPrompt(bundle, mode)
            : PromptRules.fixedStepPrompt(bundle, mode);
    messages.add(new ChatMessage(ChatMessage.Role.SYSTEM, system, List.of(), null));
    if (ask.prompt() == null) {
      messages.addAll(
          contentService.loadMessages(ask.plan().tenantId(), ask.progress().messages()));
    } else {
      messages.add(new ChatMessage(ChatMessage.Role.USER, ask.prompt(), List.of(), null));
    }
    return ContextRules.shorten(messages);
  }

  private CompletionRequest requestFor(
      ModelAsk ask, AgentBundle bundle, List<ChatMessage> messages) {
    RunPlan plan = ask.plan();
    AgentSpec spec = bundle.spec();
    long tokensLeft = Math.max(1, plan.budget().tokens() - ask.progress().tokens());
    List<ToolOffer> tools =
        ask.prompt() == null
            ? toolsFor(plan, bundle)
            : ask.fields().isEmpty() ? List.of() : List.of(NamedFields.offer(ask.fields()));
    return new CompletionRequest(
        new Payer(plan.agentId(), plan.version(), plan.runId(), tokensLeft),
        plan.isTest() ? CompletionRequest.Purpose.TEST : CompletionRequest.Purpose.LIVE,
        spec.model().tier(),
        spec.model().fallback(),
        messages,
        tools,
        ask.fields().isEmpty() ? null : NamedFields.GIVE,
        (int) Math.clamp(tokensLeft, SHORTEST_ANSWER, LONGEST_ANSWER),
        plan.budget().currency(),
        plan.rehearsal() == null ? 0 : Math.max(0, plan.rehearsal().attempt()));
  }

  private List<ToolOffer> toolsFor(RunPlan plan, AgentBundle bundle) {
    List<ToolOffer> tools =
        new ArrayList<>(PromptRules.toolsFor(bundle, findAgentService.lentTools(plan, bundle)));
    if (plan.teamCase() != null) {
      findAgentService
          .masterOf(plan)
          .ifPresent(team -> tools.addAll(TalkRules.offers(team, bundle.spec().id())));
    }
    return tools;
  }

  private ModelStep toStep(
      ModelAsk ask, AgentSpec spec, List<ChatMessage> messages, CompletionResponse response) {
    boolean isAnswer = response.toolRequests().isEmpty();
    String said = response.text() == null ? "" : response.text();
    String text = isAnswer ? OutputRules.clean(spec, said) : said;
    ChatMessage message =
        new ChatMessage(ChatMessage.Role.ASSISTANT, text, response.toolRequests(), null);
    ContentRef messageRef = contentService.saveMessage(ask.plan(), ask.stepKey(), message);
    boolean isGood = isAnswer && response.stop() != StopReason.DECLINED && !text.isBlank();
    return new ModelStep(
        messageRef,
        isGood ? contentService.saveText(ask.plan(), ask.stepKey() + "-answer", text) : null,
        ask.prompt() == null ? null : text,
        response.toolRequests(),
        response.stop(),
        isAnswer ? problemIn(spec, text, messages, response.stop()) : null,
        response.usage(),
        NamedFields.read(spec, response.toolRequests(), ask.fields()).orElse(null));
  }

  private @Nullable String problemIn(
      AgentSpec spec, String text, List<ChatMessage> messages, StopReason stop) {
    return stop == StopReason.TOO_LONG
        ? "Your answer was cut off because it was too long. Write a shorter one."
        : OutputRules.problemIn(spec, text, messages).orElse(null);
  }

  private void record(ModelAsk ask, ContentRef seen, ModelStep step, Duration time) {
    String title =
        step.toolRequests().isEmpty() || !ask.fields().isEmpty()
            ? "Wrote the answer"
            : "Chose "
                + step.toolRequests().stream()
                    .map(ToolRequest::name)
                    .collect(Collectors.joining(", "));
    recordStepService.record(
        ask.plan().tenantId(),
        new StepRow(
            ask.plan().runId(),
            ask.stepKey(),
            StepSummary.StepKind.MODEL,
            title,
            step.problem() == null ? "finished" : "needs repair",
            seen,
            step.message(),
            step.usage().totalTokens(),
            step.usage().cost(),
            time.toMillis()));
  }
}
