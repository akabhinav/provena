package com.provena.models.completion.client;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Speaks the Anthropic Messages API. */
@Component
public class AnthropicClient implements ProviderClient {

  private static final String API_VERSION = "2026-10-21";

  private final ProviderHttp http;

  public AnthropicClient(ProviderHttp http) {
    this.http = http;
  }

  @Override
  public String kind() {
    return "anthropic";
  }

  @Override
  public ModelAnswer ask(
      ProviderSettings provider, String model, CompletionRequest request, AnswerListener listener) {
    Map<String, String> headers =
        Map.of("x-api-key", provider.apiKey(), "anthropic-version", API_VERSION);
    String address = provider.address() + "/v1/messages";
    Map<String, Object> body = body(model, request);
    if (listener == AnswerListener.NOBODY) {
      return toAnswer(http.post(address, headers, body), request.tools());
    }
    body.put("stream", true);
    AnthropicStream stream = new AnthropicStream(listener);
    http.stream(address, headers, body, stream::add);
    return toAnswer(stream.whole(), request.tools());
  }

  private Map<String, Object> body(String model, CompletionRequest request) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("model", model);
    body.put("max_tokens", request.maxOutputTokens());
    body.put("system", systemText(request));
    body.put("messages", messages(request.messages()));
    if (!request.tools().isEmpty()) {
      body.put("tools", request.tools().stream().map(this::tool).toList());
      // One tool at a time, so each action is saved and checked before the next one.
      body.put("tool_choice", Map.of("type", "auto", "disable_parallel_tool_use", true));
    }
    return body;
  }

  /** Current models do not accept a forced tool, so the instruction asks for it in words. */
  private List<Map<String, Object>> systemText(CompletionRequest request) {
    String text =
        request.messages().stream()
            .filter(message -> message.role() == ChatMessage.Role.SYSTEM)
            .map(ChatMessage::text)
            .collect(Collectors.joining("\n\n"));
    if (request.mustUseTool() != null) {
      text +=
          "\n\nAnswer only by calling the tool "
              + ToolNames.toProvider(request.mustUseTool())
              + ".";
    }
    return List.of(
        Map.of("type", "text", "text", text, "cache_control", Map.of("type", "ephemeral")));
  }

  private List<Map<String, Object>> messages(List<ChatMessage> messages) {
    return messages.stream()
        .filter(message -> message.role() != ChatMessage.Role.SYSTEM)
        .map(message ->
            Map.<String, Object>of(
                "role",
                message.role() == ChatMessage.Role.ASSISTANT ? "assistant" : "user",
                "content",
                blocks(message)))
        .toList();
  }

  private List<Map<String, Object>> blocks(ChatMessage message) {
    String text = message.text() == null ? "" : message.text();
    if (message.role() == ChatMessage.Role.TOOL) {
      return List.of(
          Map.of("type", "tool_result", "tool_use_id", message.answersRequest(), "content", text));
    }
    List<Map<String, Object>> blocks = new ArrayList<>();
    if (!text.isBlank()) {
      blocks.add(Map.of("type", "text", "text", text));
    }
    for (ToolRequest request : message.toolRequests()) {
      blocks.add(
          Map.of(
              "type", "tool_use",
              "id", request.id(),
              "name", ToolNames.toProvider(request.name()),
              "input", request.arguments()));
    }
    return blocks;
  }

  private Map<String, Object> tool(ToolOffer tool) {
    return Map.of(
        "name", ToolNames.toProvider(tool.name()),
        "description", tool.description(),
        "input_schema", tool.inputSchema());
  }

  private ModelAnswer toAnswer(JsonNode answer, List<ToolOffer> tools) {
    StringBuilder text = new StringBuilder();
    List<ToolRequest> requests = new ArrayList<>();
    for (JsonNode block : answer.path("content")) {
      switch (block.path("type").asString()) {
        case "text" -> text.append(block.path("text").asString());
        case "tool_use" -> requests.add(toToolRequest(block, tools));
        default -> {
          // Thinking and other block types are not part of the answer.
        }
      }
    }
    StopReason stop = stopOf(answer.path("stop_reason").asString());
    // An unfinished answer may hold half a tool call, so its calls are thrown away.
    List<ToolRequest> safeRequests = stop == StopReason.FINISHED ? requests : List.of();
    return new ModelAnswer(
        text.toString(),
        safeRequests,
        stop,
        inputTokens(answer.path("usage")),
        answer.at("/usage/output_tokens").asLong());
  }

  private ToolRequest toToolRequest(JsonNode block, List<ToolOffer> tools) {
    return new ToolRequest(
        block.path("id").asString(),
        ToolNames.fromProvider(block.path("name").asString(), tools),
        SpecJson.readValues(block.path("input").toString()));
  }

  private StopReason stopOf(String reason) {
    return switch (reason) {
      case "end_turn", "tool_use", "stop_sequence" -> StopReason.FINISHED;
      case "refusal" -> StopReason.DECLINED;
      default -> StopReason.TOO_LONG;
    };
  }

  private long inputTokens(JsonNode usage) {
    return usage.path("input_tokens").asLong()
        + usage.path("cache_creation_input_tokens").asLong()
        + usage.path("cache_read_input_tokens").asLong();
  }
}
