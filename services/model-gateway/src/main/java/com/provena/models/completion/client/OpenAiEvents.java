package com.provena.models.completion.client;

import com.provena.models.completion.model.AnswerListener;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Hears a streamed answer of OpenAI. Its last event brings the whole answer once more. */
final class OpenAiEvents {

  private final AnswerListener listener;
  private @Nullable JsonNode whole;

  OpenAiEvents(AnswerListener listener) {
    this.listener = listener;
  }

  void add(JsonNode event) {
    switch (event.path("type").asString("")) {
      case "response.output_text.delta" -> listener.onText(event.path("delta").asString(""));
      case "response.completed", "response.incomplete", "response.failed" ->
          whole = event.path("response");
      default -> {
        // The other events only announce what comes.
      }
    }
  }

  JsonNode whole() {
    if (whole == null) {
      throw new ProviderException(
          ProviderException.Kind.USE_ANOTHER, "The provider broke off its answer", null);
    }
    return whole;
  }
}
