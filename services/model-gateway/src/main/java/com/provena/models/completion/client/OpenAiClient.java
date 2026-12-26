package com.provena.models.completion.client;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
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
import tools.jackson.databind.JsonNode;

/**
 * Speaks the Responses API of OpenAI. Its current models use tools only here, and not in the older
 * chat format that other providers copied. OpenAI is told not to keep anything.
 */
@Component
public class OpenAiClient implements ProviderClient {

  private final ProviderHttp http;

  public OpenAiClient(ProviderHttp http) {
    this.http = http;
  }

  @Override
  public String kind() {
    return "openai-responses";
  }

  @Override
  public ModelAnswer ask(
      ProviderSettings provider, String model, CompletionRequest request, AnswerListener listener) {
    Map<String, String> headers = Map.of("Authorization", "Bearer " + provider.apiKey());
    String address = provider.address() + "/responses";
    Map<String, Object> body = body(provider.request(), model, request);
    if (listener == AnswerListener.NOBODY) {
      return OpenAiAnswer.read(http.post(address, headers, body), model, request.tools());
    }
    body.put("stream", true);
    OpenAiEvents events = new OpenAiEvents(listener);
    http.stream(address, headers, body, events::add);
    return OpenAiAnswer.read(events.whole(), model, request.tools());
  }

  private Map<String, Object> body(RequestStyle style, String model, CompletionRequest request) {
    Map<String, Object> body = new LinkedHashMap<>(style.alwaysSend());
    body.put("model", model);
    body.put("max_output_tokens", style.lengthFor(request.maxOutputTokens()));
    body.put("store", false);
    body.put("include", List.of("reasoning.encrypted_content"));
    body.put(
        "input",
        request.messages().stream().flatMap(message -> items(message, model).stream()).toList());
    if (!request.tools().isEmpty()) {
      body.put("tools", request.tools().stream().map(this::tool).toList());
      body.put("parallel_tool_calls", false);
    }
    if (request.mustUseTool() != null) {
      String name = ToolNames.toProvider(request.mustUseTool());
      body.put("tool_choice", Map.of("type", "function", "name", name));
    }
    return body;
  }

  private List<Object> items(ChatMessage message, String model) {
    String text = message.text() == null ? "" : message.text();
    if (message.role() == ChatMessage.Role.TOOL) {
      return List.of(
          Map.of(
              "type", "function_call_output", "call_id", message.answersRequest(), "output", text));
    }
    List<Object> items = new ArrayList<>();
    // What the model thought comes back first, just as it was sent.
    message.toolRequests().forEach(request -> items.addAll(thoughts(request, model)));
    if (!text.isBlank()) {
      items.add(Map.of("role", message.role().name().toLowerCase(Locale.ROOT), "content", text));
    }
    message.toolRequests().forEach(request -> items.add(toolCall(request)));
    return items;
  }

  private static List<JsonNode> thoughts(ToolRequest request, String model) {
    List<JsonNode> thoughts = new ArrayList<>();
    JsonNode saved = ProviderNote.read(model, request.providerNote());
    if (saved != null) {
      saved.forEach(thoughts::add);
    }
    return thoughts;
  }

  private static Map<String, Object> toolCall(ToolRequest request) {
    return Map.of(
        "type", "function_call",
        "call_id", request.id(),
        "name", ToolNames.toProvider(request.name()),
        "arguments", SpecJson.write(request.arguments()));
  }

  private Map<String, Object> tool(ToolOffer tool) {
    return Map.of(
        "type", "function",
        "name", ToolNames.toProvider(tool.name()),
        "description", tool.description(),
        "parameters", tool.inputSchema(),
        // The strict form allows no optional fields. The runtime checks every request anyway.
        "strict", false);
  }
}
