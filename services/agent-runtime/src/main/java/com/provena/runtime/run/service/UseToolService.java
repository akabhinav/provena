package com.provena.runtime.run.service;

import com.provena.contract.tool.ToolCallRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.client.RunTracer;
import com.provena.runtime.run.client.ToolGatewayClient;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import com.provena.spec.AgentType;
import com.provena.spec.SpecJson;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Sends a tool call to the tool gateway and saves what came back as a message for the model. */
@Service
public class UseToolService {

  private static final int LARGEST_KEPT_RESULT = 100_000;

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final PlayAppService playAppService;
  private final ToolGatewayClient toolGatewayClient;
  private final RunTracer tracer;

  public UseToolService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      PlayAppService playAppService,
      ToolGatewayClient toolGatewayClient,
      RunTracer tracer) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.playAppService = playAppService;
    this.toolGatewayClient = toolGatewayClient;
    this.tracer = tracer;
  }

  public ToolStep use(ToolAsk ask) {
    RunPlan plan = ask.plan();
    ToolCallRequest request =
        new ToolCallRequest(
            ask.callId(),
            ask.tool(),
            ask.arguments(),
            plan.context(),
            ask.hasReadOutsideText(),
            ask.approvalId(),
            rehearsalOf(ask));
    Instant started = Instant.now();
    Span span = tracer.open(plan, "tool " + ask.tool());
    ToolOutcome outcome;
    try {
      outcome = toolGatewayClient.call(plan.caller(), request);
    } catch (RuntimeException failure) {
      span.setStatus(StatusCode.ERROR).end();
      throw failure;
    }
    String status = statusOf(plan, outcome);
    tracer.closeTool(span, ask.tool(), status);
    return save(ask, outcome, Duration.between(started, Instant.now()));
  }

  private ToolCallRequest.@Nullable Rehearsal rehearsalOf(ToolAsk ask) {
    if (ask.plan().rehearsal() == null) {
      return null;
    }
    if (ask.plan().rehearsal().playsApps()) {
      return new ToolCallRequest.Rehearsal(playAppService.answer(ask), ask.isRehearsedApproval());
    }
    String answers =
        contentService.load(ask.plan().tenantId(), ask.plan().rehearsal().toolAnswers());
    return new ToolCallRequest.Rehearsal(SpecJson.readValues(answers), ask.isRehearsedApproval());
  }

  private ToolStep save(ToolAsk ask, ToolOutcome outcome, Duration time) {
    ContentRef message =
        contentService.saveToolMessage(ask, textOf(outcome), outcome.isOutsideText());
    record(ask, outcome, message, time);
    return new ToolStep(
        outcome.status(),
        message,
        resultForFixedSteps(ask, outcome),
        outcome.reason(),
        outcome.isOutsideText(),
        outcome.action(),
        0,
        null);
  }

  private void record(ToolAsk ask, ToolOutcome outcome, ContentRef message, Duration time) {
    ContentRef input =
        contentService.saveText(
            ask.plan(),
            RunContentService.nameOf(ask.callId()) + "-input",
            SpecJson.write(ask.arguments()));
    recordStepService.record(
        ask.plan().tenantId(),
        new StepRow(
            ask.plan().runId(),
            RunContentService.nameOf(ask.callId()),
            StepSummary.StepKind.TOOL,
            ask.tool(),
            statusOf(ask.plan(), outcome),
            input,
            message,
            0,
            BigDecimal.ZERO,
            time.toMillis()));
  }

  /** In a trial, the timeline says what would have happened to an action. */
  private String statusOf(RunPlan plan, ToolOutcome outcome) {
    boolean isTrialNote =
        plan.isTrial()
            && outcome.result() instanceof Map<?, ?> result
            && result.get(ToolOutcome.TRIAL) != null;
    return isTrialNote
        ? String.valueOf(((Map<?, ?>) outcome.result()).get(ToolOutcome.TRIAL))
        : outcome.status().name().toLowerCase(Locale.ROOT);
  }

  private String textOf(ToolOutcome outcome) {
    return switch (outcome.status()) {
      case FINISHED -> outcome.result() == null ? "Done." : SpecJson.write(outcome.result());
      case FAILED -> "This failed: " + outcome.reason();
      case REFUSED -> "This is not allowed: " + outcome.reason();
      case NEEDS_APPROVAL, NEEDS_CHECK ->
          "This was not done, because a person must decide first: " + outcome.reason();
    };
  }

  /** Only a fixed workflow uses values from earlier steps. For others the workflow stays small. */
  private @Nullable Object resultForFixedSteps(ToolAsk ask, ToolOutcome outcome) {
    if (outcome.result() == null
        || findAgentService.bundleOf(ask.plan()).spec().type() != AgentType.WORKFLOW) {
      return null;
    }
    if (SpecJson.write(outcome.result()).length() > LARGEST_KEPT_RESULT) {
      throw new InvalidRequestException(
          "The answer of " + ask.tool() + " is too large for a workflow");
    }
    return outcome.result();
  }
}
