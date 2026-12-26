package com.provena.models.completion.client;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.models.completion.model.ModelSettings.RequestStyle;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/** Speaks the chat completions format that OpenAI, vLLM and many others share. */
@Component
public class OpenAiStyleClient implements ProviderClient {

  private final ProviderHttp http;

  public OpenAiStyleClient(ProviderHttp http) {
    this.http = http;
  }

  @Override
  public String kind() {
    return "openai";
  }

  @Override
  public ModelAnswer ask(
      ProviderSettings provider, String model, CompletionRequest request, AnswerListener listener) {
    Map<String, String> headers = Map.of("Authorization", "Bearer " + provider.apiKey());
    String address = provider.address() + "/chat/completions";
    Map<String, Object> body = body(provider.request(), model, request);
    if (listener == AnswerListener.NOBODY) {
      return toAnswer(http.post(address, headers, body), request.tools());
    }
    body.put("stream", true);
    // Without this, nobody would know what the answer costs.
    body.put("stream_options", Map.of("include_usage", true));
    OpenAiStream stream = new OpenAiStream(listener);
    http.stream(address, headers, body, stream::add);
    return toAnswer(stream.whole(), request.tools());
  }

  private Map<String, Object> body(RequestStyle style, String model, CompletionRequest request) {
    Map<String, Object> body = new LinkedHashMap<>(style.alwaysSend());
    body.put("model", model);
    body.put(style.lengthField(), style.lengthFor(request.maxOutputTokens()));
    body.put("messages", messages(style, request));
    if (!request.tools().isEmpty()) {
      body.put("tools", request.tools().stream().map(this::tool).toList());
      body.put("parallel_tool_calls", false);
    }
    if (request.mustUseTool() != null) {
      String name = ToolNames.toProvider(request.mustUseTool());
      body.put("tool_choice", Map.of("type", "function", "function", Map.of("name", name)));
    }
    return body;
  }

  private List<Map<String, Object>> messages(RequestStyle style, CompletionRequest request) {
    return request.messages().stream().map(message -> message(style, message)).toList();
  }

  private Map<String, Object> message(RequestStyle style, ChatMessage message) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("role", message.role().name().toLowerCase(Locale.ROOT));
    result.put("content", message.text() == null ? "" : message.text());
    if (message.answersRequest() != null) {
      result.put("tool_call_id", message.answersRequest());
    }
    if (!message.toolRequests().isEmpty()) {
      result.put(
          "tool_calls",
          message.toolRequests().stream().map(request -> toolCall(style, request)).toList());
    }
    return result;
  }

  private Map<String, Object> toolCall(RequestStyle style, ToolRequest request) {
    Map<String, Object> function =
        Map.of(
            "name", ToolNames.toProvider(request.name()),
            "arguments", SpecJson.write(request.arguments()));
    Map<String, Object> call = new LinkedHashMap<>();
    call.put("id", request.id());
    call.put("type", "function");
    call.put("function", function);
    if (style.signsToolRequests()) {
      call.put("extra_content", ToolSignatures.toProvider(request));
    }
    return call;
  }

  private Map<String, Object> tool(ToolOffer tool) {
    Map<String, Object> function =
        Map.of(
            "name", ToolNames.toProvider(tool.name()),
            "description", tool.description(),
            "parameters", tool.inputSchema());
    return Map.of("type", "function", "function", function);
  }

  private ModelAnswer toAnswer(JsonNode answer, List<ToolOffer> tools) {
    JsonNode choice = answer.at("/choices/0");
    List<ToolRequest> requests = new ArrayList<>();
    for (JsonNode call : choice.at("/message/tool_calls")) {
      requests.add(toToolRequest(call, tools));
    }
    StopReason stop = stopOf(choice.path("finish_reason").asString(""));
    // An unfinished answer may hold half a tool call, so its calls are thrown away.
    List<ToolRequest> safeRequests = stop == StopReason.FINISHED ? requests : List.of();
    return new ModelAnswer(
        choice.at("/message/content").asString(""),
        safeRequests,
        stop,
        answer.at("/usage/prompt_tokens").asLong(),
        writtenTokens(answer.path("usage")));
  }

  /** Some providers leave out the tokens for thinking here, but count them in the total. */
  private static long writtenTokens(JsonNode usage) {
    long rest = usage.path("total_tokens").asLong() - usage.path("prompt_tokens").asLong();
    return Math.max(usage.path("completion_tokens").asLong(), rest);
  }

  private ToolRequest toToolRequest(JsonNode call, List<ToolOffer> tools) {
    String name = ToolNames.fromProvider(call.at("/function/name").asString(), tools);
    return new ToolRequest(
        call.path("id").asString(), name, arguments(call), ToolSignatures.fromProvider(call));
  }

  /** Broken JSON becomes an empty request. The runtime then tells the model what is missing. */
  private Map<String, Object> arguments(JsonNode call) {
    try {
      return SpecJson.readValues(call.at("/function/arguments").asString("{}"));
    } catch (JacksonException broken) {
      return Map.of();
    }
  }

  private StopReason stopOf(String reason) {
    return switch (reason) {
      case "length" -> StopReason.TOO_LONG;
      case "content_filter" -> StopReason.DECLINED;
      default -> StopReason.FINISHED;
    };
  }
}
