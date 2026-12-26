package com.provena.models.completion.client;

import com.provena.models.completion.model.AnswerListener;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;

/** Puts the pieces of an OpenAI-style stream together, into the form of an answer in one piece. */
final class OpenAiStream {

  private final AnswerListener listener;
  private final StringBuilder text = new StringBuilder();
  private final Map<Integer, Call> calls = new TreeMap<>();
  private String finish = "length";
  private Object usage = Map.of();

  OpenAiStream(AnswerListener listener) {
    this.listener = listener;
  }

  /** The last piece brings the usage, and has no choice at all. */
  void add(JsonNode piece) {
    if (piece.path("usage").isObject()) {
      usage = piece.path("usage");
    }
    JsonNode choice = piece.at("/choices/0");
    String said = choice.at("/delta/content").asString("");
    if (!said.isEmpty()) {
      text.append(said);
      listener.onText(said);
    }
    for (JsonNode call : choice.at("/delta/tool_calls")) {
      calls.computeIfAbsent(call.path("index").asInt(0), place -> new Call()).add(call);
    }
    if (choice.path("finish_reason").isString()) {
      finish = choice.path("finish_reason").asString();
    }
  }

  JsonNode whole() {
    List<Object> requests = new ArrayList<>();
    calls.values().forEach(call -> requests.add(call.whole()));
    Map<String, Object> message = new LinkedHashMap<>();
    message.put("content", text.toString());
    message.put("tool_calls", requests);
    return SpecJson.MAPPER.valueToTree(
        Map.of(
            "choices",
            List.of(Map.of("finish_reason", finish, "message", message)),
            "usage",
            usage));
  }

  private static final class Call {
    private final StringBuilder arguments = new StringBuilder();
    private String id = "";
    private String name = "";
    private JsonNode extra = SpecJson.MAPPER.createObjectNode();

    void add(JsonNode piece) {
      id = piece.path("id").asString(id);
      name = piece.at("/function/name").asString(name);
      extra = piece.path("extra_content").isObject() ? piece.path("extra_content") : extra;
      arguments.append(piece.at("/function/arguments").asString(""));
    }

    Map<String, Object> whole() {
      return Map.of(
          "id", id,
          "function", Map.of("name", name, "arguments", arguments.toString()),
          "extra_content", extra);
    }
  }
}
