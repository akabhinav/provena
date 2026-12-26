package com.provena.models.completion.client;

import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/** Reads an answer in the format of OpenAI's Responses API. */
final class OpenAiAnswer {

  private OpenAiAnswer() {}

  static ModelAnswer read(JsonNode answer, String model, List<ToolOffer> tools) {
    if ("failed".equals(answer.path("status").asString(""))) {
      throw new ProviderException(
          ProviderException.Kind.USE_ANOTHER, "The provider could not finish its answer", null);
    }
    StringBuilder text = new StringBuilder();
    List<JsonNode> thoughts = new ArrayList<>();
    List<ToolRequest> requests = new ArrayList<>();
    boolean declined = false;
    for (JsonNode item : answer.path("output")) {
      switch (item.path("type").asString("")) {
        case "reasoning" -> thoughts.add(item);
        case "message" -> declined |= readMessage(item, text);
        case "function_call" -> {
          requests.add(toToolRequest(item, noteOf(model, thoughts), tools));
          thoughts.clear();
        }
        default -> {
          // Other kinds belong to tools that we never offer.
        }
      }
    }
    StopReason stop = declined ? StopReason.DECLINED : stopOf(answer);
    // An unfinished answer may hold half a tool call, so its calls are thrown away.
    return new ModelAnswer(
        text.toString(),
        stop == StopReason.FINISHED ? requests : List.of(),
        stop,
        answer.at("/usage/input_tokens").asLong(),
        answer.at("/usage/output_tokens").asLong());
  }

  /** Says whether the model refused. */
  private static boolean readMessage(JsonNode message, StringBuilder text) {
    boolean declined = false;
    for (JsonNode part : message.path("content")) {
      text.append(part.path("text").asString("")).append(part.path("refusal").asString(""));
      declined |= part.has("refusal");
    }
    return declined;
  }

  private static @Nullable String noteOf(String model, List<JsonNode> thoughts) {
    return thoughts.isEmpty() ? null : ProviderNote.write(model, List.copyOf(thoughts));
  }

  private static ToolRequest toToolRequest(
      JsonNode call, @Nullable String note, List<ToolOffer> tools) {
    return new ToolRequest(
        call.path("call_id").asString(),
        ToolNames.fromProvider(call.path("name").asString(), tools),
        arguments(call),
        note);
  }

  /** Broken JSON becomes an empty request. The runtime then tells the model what is missing. */
  private static Map<String, Object> arguments(JsonNode call) {
    try {
      return SpecJson.readValues(call.path("arguments").asString("{}"));
    } catch (JacksonException broken) {
      return Map.of();
    }
  }

  private static StopReason stopOf(JsonNode answer) {
    if (!"incomplete".equals(answer.path("status").asString(""))) {
      return StopReason.FINISHED;
    }
    String reason = answer.at("/incomplete_details/reason").asString("");
    return "content_filter".equals(reason) ? StopReason.DECLINED : StopReason.TOO_LONG;
  }
}
