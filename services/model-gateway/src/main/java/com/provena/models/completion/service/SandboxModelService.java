package com.provena.models.completion.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Payer;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.platform.security.SandboxRun;
import com.provena.spec.ModelTier;
import com.provena.spec.RunMode;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** Translates between the OpenAI format and our own, for code inside a sandbox. */
@Service
public class SandboxModelService {

  private static final int STANDARD_OUTPUT = 4_000;
  private static final int LONGEST_OUTPUT = 32_000;

  /** Longer than any sandbox may live, so the count of a run never starts again half way. */
  private static final int LONGEST_RUN_SECONDS = 3_600;

  private final ModelCallService modelCallService;
  private final ReadUsageService readUsageService;

  public SandboxModelService(ModelCallService modelCallService, ReadUsageService readUsageService) {
    this.modelCallService = modelCallService;
    this.readUsageService = readUsageService;
  }

  public Map<String, Object> complete(UUID tenantId, SandboxRun run, JsonNode body) {
    stopIfMoneyIsSpent(tenantId, run);
    CompletionResponse answer = modelCallService.complete(tenantId, toRequest(run, body));
    Map<String, Object> message = new LinkedHashMap<>();
    message.put("role", "assistant");
    message.put("content", answer.text());
    message.put("tool_calls", answer.toolRequests().stream().map(this::toToolCall).toList());
    String finish = answer.toolRequests().isEmpty() ? "stop" : "tool_calls";
    return Map.of(
        "object", "chat.completion",
        "model", answer.model(),
        "choices", List.of(Map.of("index", 0, "message", message, "finish_reason", finish)),
        "usage",
            Map.of(
                "prompt_tokens", answer.usage().inputTokens(),
                "completion_tokens", answer.usage().outputTokens(),
                "total_tokens", answer.usage().totalTokens()));
  }

  /**
   * The price of a call is known only afterwards, so the last call may go a little over the limit,
   * as it may for every other agent.
   */
  private void stopIfMoneyIsSpent(UUID tenantId, SandboxRun run) {
    BigDecimal spent = readUsageService.ofRun(tenantId, run.runId()).cost();
    if (spent.compareTo(run.costLeft()) >= 0) {
      throw new BudgetUsedUpException(
          "This run has reached its cost limit of %s %s"
              .formatted(run.costLeft().toPlainString(), run.currency()));
    }
  }

  private CompletionRequest toRequest(SandboxRun run, JsonNode body) {
    List<ChatMessage> messages = new ArrayList<>();
    body.path("messages").forEach(message -> messages.add(toMessage(message)));
    List<ToolOffer> tools = new ArrayList<>();
    body.path("tools").forEach(tool -> tools.add(toOffer(tool.path("function"))));
    return new CompletionRequest(
        new Payer(run.agentId(), run.version(), run.runId(), run.tokensLeft())
            .forWholeRun(LONGEST_RUN_SECONDS),
        run.mode() == RunMode.TEST
            ? CompletionRequest.Purpose.TEST
            : CompletionRequest.Purpose.LIVE,
        tierOf(body.path("model").asString("balanced")),
        null,
        messages,
        tools,
        null,
        // The program chooses this number. A negative one would give it tokens back.
        Math.clamp(body.path("max_completion_tokens").asInt(STANDARD_OUTPUT), 1, LONGEST_OUTPUT),
        run.currency(),
        0);
  }

  private ModelTier tierOf(String name) {
    return switch (name) {
      case "fast" -> ModelTier.FAST;
      case "deep" -> ModelTier.DEEP;
      default -> ModelTier.BALANCED;
    };
  }

  private ChatMessage toMessage(JsonNode message) {
    List<ToolRequest> requests = new ArrayList<>();
    for (JsonNode call : message.path("tool_calls")) {
      Map<String, Object> arguments =
          SpecJson.readValues(call.at("/function/arguments").asString("{}"));
      requests.add(
          new ToolRequest(
              call.path("id").asString(), call.at("/function/name").asString(), arguments));
    }
    String role = message.path("role").asString("user").toUpperCase(Locale.ROOT);
    return new ChatMessage(
        ChatMessage.Role.valueOf(role),
        message.path("content").asString(""),
        requests,
        message.path("tool_call_id").asString(null));
  }

  private ToolOffer toOffer(JsonNode function) {
    return new ToolOffer(
        function.path("name").asString(),
        function.path("description").asString(""),
        SpecJson.readValues(function.path("parameters").toString()));
  }

  private Map<String, Object> toToolCall(ToolRequest request) {
    return Map.of(
        "id", request.id(),
        "type", "function",
        "function",
            Map.of("name", request.name(), "arguments", SpecJson.write(request.arguments())));
  }
}
