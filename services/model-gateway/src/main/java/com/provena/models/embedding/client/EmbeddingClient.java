package com.provena.models.embedding.client;

import com.provena.models.completion.client.ProviderException;
import com.provena.models.completion.client.ProviderHttp;
import com.provena.models.completion.model.ModelSettings.EmbeddingSettings;
import com.provena.platform.error.TryAgainLaterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Calls an OpenAI-style embedding service. */
@Component
public class EmbeddingClient {

  private final ProviderHttp http;

  public EmbeddingClient(ProviderHttp http) {
    this.http = http;
  }

  public Result embed(EmbeddingSettings settings, List<String> texts) {
    Map<String, Object> body =
        Map.of("model", settings.model(), "input", texts, "dimensions", settings.dimensions());
    try {
      Map<String, String> headers = Map.of("Authorization", "Bearer " + settings.apiKey());
      JsonNode answer = http.post(settings.address() + "/embeddings", headers, body);
      return new Result(vectorsIn(answer), answer.at("/usage/total_tokens").asLong());
    } catch (ProviderException error) {
      throw new TryAgainLaterException("The embedding model is not available", 15);
    }
  }

  private List<List<Double>> vectorsIn(JsonNode answer) {
    List<List<Double>> vectors = new ArrayList<>();
    for (JsonNode item : answer.path("data")) {
      List<Double> vector = new ArrayList<>();
      item.path("embedding").forEach(number -> vector.add(number.asDouble()));
      vectors.add(vector);
    }
    return vectors;
  }

  /** The vectors, and how many tokens they used. */
  public record Result(List<List<Double>> vectors, long tokens) {}
}
