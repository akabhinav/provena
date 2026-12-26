package com.provena.models.completion.client;

import com.provena.models.completion.model.AnswerListener;
import com.provena.spec.SpecJson;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;

/** Puts the events of an Anthropic stream together, into the form of an answer in one piece. */
final class AnthropicStream {

  private final AnswerListener listener;
  private final Map<Integer, Block> blocks = new TreeMap<>();
  private final Map<String, Object> usage = new LinkedHashMap<>();
  private String stop = "max_tokens";

  AnthropicStream(AnswerListener listener) {
    this.listener = listener;
  }

  void add(JsonNode event) {
    switch (event.path("type").asString("")) {
      case "message_start" -> addUsage(event.at("/message/usage"));
      case "content_block_start" ->
          blocks.put(event.path("index").asInt(), new Block(event.path("content_block")));
      case "content_block_delta" -> addDelta(event.path("index").asInt(), event.path("delta"));
      case "message_delta" -> {
        stop = event.at("/delta/stop_reason").asString(stop);
        addUsage(event.path("usage"));
      }
      case "error" ->
          throw new ProviderException(
              ProviderException.Kind.USE_ANOTHER, "The provider broke off its answer", null);
      default -> {
        // Signs of life and events that this version does not need.
      }
    }
  }

  JsonNode whole() {
    return SpecJson.MAPPER.valueToTree(
        Map.of(
            "content", blocks.values().stream().map(Block::whole).toList(),
            "stop_reason", stop,
            "usage", usage));
  }

  private void addDelta(int index, JsonNode delta) {
    Block block = blocks.get(index);
    String said = delta.path("text").asString("");
    if (block == null) {
      return;
    }
    block.said.append(said).append(delta.path("partial_json").asString(""));
    if (!said.isEmpty()) {
      listener.onText(said);
    }
  }

  /** Later events repeat a number with its newest value. */
  private void addUsage(JsonNode numbers) {
    numbers.properties().forEach(number -> usage.put(number.getKey(), number.getValue()));
  }

  private static final class Block {
    private final JsonNode start;
    private final StringBuilder said = new StringBuilder();

    Block(JsonNode start) {
      this.start = start;
    }

    Map<String, Object> whole() {
      String type = start.path("type").asString("");
      Map<String, Object> whole = new LinkedHashMap<>();
      whole.put("type", type);
      if ("tool_use".equals(type)) {
        whole.put("id", start.path("id").asString(""));
        whole.put("name", start.path("name").asString(""));
        whole.put("input", inputOf(said.toString()));
      } else {
        whole.put("text", start.path("text").asString("") + said);
      }
      return whole;
    }

    /** An answer that was cut off holds half a request. Nobody uses that one. */
    private static Map<String, Object> inputOf(String json) {
      try {
        return json.isBlank() ? Map.of() : SpecJson.readValues(json);
      } catch (tools.jackson.core.JacksonException half) {
        return Map.of();
      }
    }
  }
}
