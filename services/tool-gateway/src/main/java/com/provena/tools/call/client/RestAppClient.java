package com.provena.tools.call.client;

import com.provena.platform.http.OutsideHttp;
import com.provena.tools.call.client.AppLookup.Answer;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** Calls business apps that have a normal web API. */
@Component
public class RestAppClient implements AppClient {

  private static final Pattern PATH_FIELD = Pattern.compile("\\{([^}]+)}");
  private static final Duration LONGEST_CALL = Duration.ofSeconds(20);

  private final CredentialBroker credentialBroker;
  private final RestClient http;

  public RestAppClient(CredentialBroker credentialBroker, OutsideHttp outsideHttp) {
    this.credentialBroker = credentialBroker;
    this.http = outsideHttp.client(LONGEST_CALL);
  }

  @Override
  public Connection.Kind kind() {
    return Connection.Kind.REST;
  }

  @Override
  public AppResult send(Connection connection, PreparedCall call) {
    Tool.Route route = call.tool().route();
    Map<String, Object> arguments = new LinkedHashMap<>(call.request().arguments());
    if (climbsOut(route.path(), arguments)) {
      return AppResult.refused("A value of this action cannot be part of a web address");
    }
    URI address = address(connection, route.path(), arguments, route.queryFields());
    HttpMethod method = HttpMethod.valueOf(route.method());
    RestClient.RequestBodySpec request =
        http.method(method)
            .uri(address)
            .headers(headers ->
                credentialBroker.headersFor(call.tenantId(), connection).forEach(headers::set));
    if (route.repeatKeyHeader() != null) {
      request.header(route.repeatKeyHeader(), call.request().callId());
    }
    if (method != HttpMethod.GET && !arguments.isEmpty()) {
      request.contentType(MediaType.APPLICATION_JSON).body(arguments);
    }
    return exchange(connection, request);
  }

  @Override
  public AppLookup lookUp(Connection connection, PreparedCall call) {
    Tool.Route route = call.tool().route();
    if (route.lookUpPath() == null) {
      // An app that knows our key gives back the first result, so sending again is safe.
      boolean isSafeToRepeat = route.repeatKeyHeader() != null;
      return AppLookup.of(isSafeToRepeat ? Answer.NEVER_HAPPENED : Answer.CANNOT_TELL);
    }
    Map<String, Object> fields = new LinkedHashMap<>(call.request().arguments());
    fields.put("call_id", call.request().callId());
    URI address = address(connection, route.lookUpPath(), fields, List.of());
    try {
      Object found =
          http.get()
              .uri(address)
              .headers(headers ->
                  credentialBroker.headersFor(call.tenantId(), connection).forEach(headers::set))
              .retrieve()
              .body(Object.class);
      return new AppLookup(Answer.FOUND, AppResult.done(found));
    } catch (RestClientResponseException refused) {
      boolean isMissing = refused.getStatusCode().value() == HttpStatus.NOT_FOUND.value();
      return AppLookup.of(isMissing ? Answer.NEVER_HAPPENED : Answer.CANNOT_TELL);
    } catch (ResourceAccessException unreachable) {
      return AppLookup.of(Answer.CANNOT_TELL);
    }
  }

  private AppResult exchange(Connection connection, RestClient.RequestBodySpec request) {
    try {
      return AppResult.done(request.retrieve().body(Object.class));
    } catch (RestClientResponseException refused) {
      if (refused.getStatusCode().is4xxClientError()) {
        return AppResult.refused(
            connection.name() + " refused this: " + shorten(refused.getResponseBodyAsString()));
      }
      throw new OutcomeUnknownException(connection.name());
    } catch (ResourceAccessException unreachable) {
      throw new OutcomeUnknownException(connection.name());
    }
  }

  /** Some servers decode a value first, and would then read ".." as "one folder up". */
  private boolean climbsOut(String path, Map<String, Object> arguments) {
    return PATH_FIELD
        .matcher(path)
        .results()
        .map(field -> String.valueOf(arguments.get(field.group(1))))
        .flatMap(value -> Arrays.stream(value.split("[/\\\\]")))
        .anyMatch(part -> ".".equals(part) || "..".equals(part));
  }

  /** Moves path and query values out of the arguments. What is left becomes the body. */
  private URI address(
      Connection connection, String path, Map<String, Object> arguments, List<String> queryFields) {
    Matcher fields = PATH_FIELD.matcher(path);
    String filledPath =
        fields.replaceAll(
            field -> Matcher.quoteReplacement(encode(arguments.remove(field.group(1)))));
    String query =
        queryFields.stream()
            .filter(arguments::containsKey)
            .map(name -> encode(name) + "=" + encode(arguments.remove(name)))
            .collect(Collectors.joining("&"));
    String base = connection.address().replaceAll("/+$", "");
    return URI.create(base + filledPath + (query.isEmpty() ? "" : "?" + query));
  }

  private String encode(@Nullable Object value) {
    return URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8).replace("+", "%20");
  }

  private String shorten(String text) {
    return text.length() > 300 ? text.substring(0, 300) : text;
  }
}
