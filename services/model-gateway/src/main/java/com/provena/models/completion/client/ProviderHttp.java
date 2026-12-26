package com.provena.models.completion.client;

import com.provena.spec.SpecJson;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/** The HTTP part that every provider adapter shares. */
@Component
public class ProviderHttp {

  private static final Duration LONGEST_ANSWER = Duration.ofSeconds(90);

  private final RestClient http;

  public ProviderHttp(RestClient.Builder builder) {
    JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory();
    requests.setReadTimeout(LONGEST_ANSWER);
    this.http = builder.clone().requestFactory(requests).build();
  }

  public JsonNode post(String address, Map<String, String> headers, Object body) {
    try {
      return http.post()
          .uri(address)
          .headers(all -> headers.forEach(all::set))
          .contentType(MediaType.APPLICATION_JSON)
          // As bytes, so that the length is known. Not every provider accepts a body without it.
          .body(SpecJson.write(body).getBytes(StandardCharsets.UTF_8))
          .retrieve()
          .body(JsonNode.class);
    } catch (RestClientResponseException refused) {
      // The cause holds the words of the provider. They may repeat the prompt, so nobody logs them.
      throw new ProviderException(
          kindOf(refused.getStatusCode()), explain(refused.getStatusCode()), refused);
    } catch (ResourceAccessException unreachable) {
      throw new ProviderException(
          ProviderException.Kind.USE_ANOTHER, "The provider did not answer in time", unreachable);
    }
  }

  /** Reads an answer that comes in pieces, and hands on each piece at once. */
  public void stream(
      String address, Map<String, String> headers, Object body, Consumer<JsonNode> onPiece) {
    try {
      http.post()
          .uri(address)
          .headers(all -> headers.forEach(all::set))
          .contentType(MediaType.APPLICATION_JSON)
          .body(SpecJson.write(body).getBytes(StandardCharsets.UTF_8))
          .exchange((request, answer) -> {
            if (answer.getStatusCode().isError()) {
              throw new ProviderException(
                  kindOf(answer.getStatusCode()), explain(answer.getStatusCode()), null);
            }
            readPieces(answer.getBody(), onPiece);
            return null;
          });
    } catch (ResourceAccessException broken) {
      throw new ProviderException(
          ProviderException.Kind.USE_ANOTHER, "The provider broke off its answer", broken);
    }
  }

  private static void readPieces(InputStream answer, Consumer<JsonNode> onPiece)
      throws IOException {
    BufferedReader lines =
        new BufferedReader(new InputStreamReader(answer, StandardCharsets.UTF_8));
    for (String line = lines.readLine(); line != null; line = lines.readLine()) {
      String piece = line.startsWith("data:") ? line.substring("data:".length()).strip() : "";
      if (piece.startsWith("{")) {
        onPiece.accept(SpecJson.MAPPER.readTree(piece));
      }
    }
  }

  private String explain(HttpStatusCode status) {
    String meaning =
        switch (status.value()) {
          case 401, 403 -> ". It does not accept the key";
          case 402 -> ". The account has no money left";
          case 404 -> ". It does not know this model or address";
          case 429 -> ". Too many questions in a short time";
          default -> "";
        };
    return "The provider answered " + status + meaning;
  }

  private ProviderException.Kind kindOf(HttpStatusCode status) {
    boolean isTheirProblem =
        status.is5xxServerError()
            || status.value() == HttpStatus.TOO_MANY_REQUESTS.value()
            || status.value() == HttpStatus.UNAUTHORIZED.value()
            || status.value() == HttpStatus.PAYMENT_REQUIRED.value()
            || status.value() == HttpStatus.NOT_FOUND.value()
            || status.value() == HttpStatus.FORBIDDEN.value();
    return isTheirProblem ? ProviderException.Kind.USE_ANOTHER : ProviderException.Kind.OUR_MISTAKE;
  }
}
