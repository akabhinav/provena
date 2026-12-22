package com.provena.models.completion.client;

import java.time.Duration;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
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
          .body(body)
          .retrieve()
          .body(JsonNode.class);
    } catch (RestClientResponseException refused) {
      throw new ProviderException(
          kindOf(refused.getStatusCode()), "The provider answered " + refused.getStatusCode());
    } catch (ResourceAccessException unreachable) {
      throw new ProviderException(
          ProviderException.Kind.USE_ANOTHER, "The provider did not answer in time");
    }
  }

  private ProviderException.Kind kindOf(HttpStatusCode status) {
    boolean isTheirProblem =
        status.is5xxServerError()
            || status.value() == HttpStatus.TOO_MANY_REQUESTS.value()
            || status.value() == HttpStatus.UNAUTHORIZED.value()
            || status.value() == HttpStatus.FORBIDDEN.value();
    return isTheirProblem ? ProviderException.Kind.USE_ANOTHER : ProviderException.Kind.OUR_MISTAKE;
  }
}
