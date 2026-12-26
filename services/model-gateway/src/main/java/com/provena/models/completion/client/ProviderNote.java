package com.provena.models.completion.client;

import com.provena.spec.SpecJson;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** Packs what a provider wants back, with its name, so that no other provider ever gets it. */
final class ProviderNote {

  private ProviderNote() {}

  static String write(String kind, Object content) {
    return SpecJson.write(Map.of("kind", kind, "content", content));
  }

  static @Nullable JsonNode read(String kind, @Nullable String note) {
    if (note == null) {
      return null;
    }
    JsonNode saved = SpecJson.MAPPER.readTree(note);
    return kind.equals(saved.path("kind").asString("")) ? saved.path("content") : null;
  }
}
