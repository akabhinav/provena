package com.provena.platform.http;

import com.provena.platform.error.ErrorResponse;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.InternalTokens;
import com.provena.spec.SpecJson;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;

/** Calls one other Provena service and turns its errors into ours. */
public class InternalClient {

  private final RestClient http;
  private final String serviceName;
  private final InternalTokens tokens;

  InternalClient(RestClient http, String serviceName, InternalTokens tokens) {
    this.http = http;
    this.serviceName = serviceName;
    this.tokens = tokens;
  }

  public <T> T post(Caller caller, String path, Object body, Class<T> answerType) {
    return send(caller, () -> http.post().uri(path).body(body), answerType);
  }

  public <T> T put(Caller caller, String path, Object body, Class<T> answerType) {
    return send(caller, () -> http.put().uri(path).body(body), answerType);
  }

  public <T> T get(Caller caller, String path, Class<T> answerType) {
    return send(caller, () -> http.get().uri(path), answerType);
  }

  /** Reads an answer that comes line by line, and hands on each line at once. */
  public void postForLines(Caller caller, String path, Object body, Consumer<String> onLine) {
    try {
      http.post()
          .uri(path)
          .body(body)
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(serviceName, caller))
          .exchange((sent, answer) -> {
            if (answer.getStatusCode().isError()) {
              throwRemoteError(answer);
            }
            new BufferedReader(new InputStreamReader(answer.getBody(), StandardCharsets.UTF_8))
                .lines()
                .forEach(onLine);
            return null;
          });
    } catch (ResourceAccessException | UncheckedIOException broken) {
      throw new RemoteCallException(
          HttpStatus.GATEWAY_TIMEOUT, "unreachable", serviceName + " did not answer in time", 0);
    }
  }

  private <T> T send(
      Caller caller, Supplier<RestClient.RequestHeadersSpec<?>> request, Class<T> answerType) {
    try {
      return request
          .get()
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue(serviceName, caller))
          .retrieve()
          .onStatus(HttpStatusCode::isError, (sent, answer) -> throwRemoteError(answer))
          .body(answerType);
    } catch (ResourceAccessException unreachable) {
      throw new RemoteCallException(
          HttpStatus.GATEWAY_TIMEOUT, "unreachable", serviceName + " did not answer in time", 0);
    }
  }

  private void throwRemoteError(ClientHttpResponse answer) throws IOException {
    HttpStatus status = HttpStatus.valueOf(answer.getStatusCode().value());
    String retryAfter = answer.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
    int afterSeconds = retryAfter == null ? 0 : Integer.parseInt(retryAfter);
    ErrorResponse error = readError(answer.getBody().readAllBytes());
    throw new RemoteCallException(status, error.code(), error.message(), afterSeconds);
  }

  private ErrorResponse readError(byte[] body) {
    try {
      ErrorResponse error = SpecJson.MAPPER.readValue(body, ErrorResponse.class);
      return error.code() == null ? unknownError() : error;
    } catch (JacksonException notOurFormat) {
      return unknownError();
    }
  }

  private ErrorResponse unknownError() {
    return new ErrorResponse("remote_error", serviceName + " refused the request", "");
  }
}
