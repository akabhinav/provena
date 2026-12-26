package com.provena.models.completion.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.completion.ToolRequest;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ToolSignaturesTest {

  @Test
  void aSignatureOfGeminiGoesBackUnchanged() {
    JsonNode call =
        SpecJson.MAPPER.readTree(
            "{\"extra_content\":{\"google\":{\"thought_signature\":\"abc\"}}}");
    ToolRequest request =
        new ToolRequest("c1", "orders.get", Map.of(), ToolSignatures.fromProvider(call));

    assertThat(ToolSignatures.toProvider(request))
        .isEqualTo(Map.of("google", Map.of("thought_signature", "abc")));
  }

  @Test
  void aRequestOfAnotherModelGetsTheWordForNoSignature() {
    String note = ProviderNote.write("gpt", List.of("thoughts"));

    assertThat(ToolSignatures.toProvider(new ToolRequest("c1", "a.b", Map.of(), note)))
        .isEqualTo(
            Map.of("google", Map.of("thought_signature", "skip_thought_signature_validator")));
  }
}
