package com.provena.models.completion.client;

import com.provena.contract.completion.ToolRequest;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * Gemini signs each tool request and refuses the next step without the signature. Requests of
 * another model have none, and for those Google documents a fixed word.
 */
final class ToolSignatures {

  private static final String KIND = "google";
  private static final String UNSIGNED = "skip_thought_signature_validator";

  private ToolSignatures() {}

  static @Nullable String fromProvider(JsonNode call) {
    String signature = call.at("/extra_content/google/thought_signature").asString("");
    return signature.isEmpty() ? null : ProviderNote.write(KIND, signature);
  }

  static Map<String, Object> toProvider(ToolRequest request) {
    JsonNode signature = ProviderNote.read(KIND, request.providerNote());
    String value = signature == null ? UNSIGNED : signature.asString();
    return Map.of("google", Map.of("thought_signature", value));
  }
}
