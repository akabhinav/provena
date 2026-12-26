package com.provena.tools.connection.client;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.http.OutsideHttp;
import com.provena.tools.connection.rules.SignInRules;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** Reads what an app and its sign-in server say about themselves. */
@Component
public class AppDescriptionClient {

  private static final Duration LONGEST_CALL = Duration.ofSeconds(10);
  private static final Map<String, Object> HELLO =
      Map.of(
          "jsonrpc",
          "2.0",
          "id",
          1,
          "method",
          "initialize",
          "params",
          Map.of(
              "protocolVersion",
              "2025-11-25",
              "capabilities",
              Map.of(),
              "clientInfo",
              Map.of("name", "Provena", "version", "1")));

  private final OutsideAddressCheck addressCheck;
  private final RestClient http;

  public AppDescriptionClient(OutsideAddressCheck addressCheck, OutsideHttp outsideHttp) {
    this.addressCheck = addressCheck;
    this.http = outsideHttp.client(LONGEST_CALL);
  }

  /** What an app wants from somebody who comes without a token. */
  public record Demand(String server, @Nullable String scope, @Nullable String resource) {}

  public Demand demandOf(String address) {
    URI app = URI.create(address);
    addressCheck.requireOutside(app);
    String header = firstAnswer(address);
    Optional<String> named = SignInRules.partOf(header, "resource_metadata");
    List<String> places = named.map(List::of).orElseGet(() -> WellKnown.ofApp(app));
    JsonNode about = readFirst(places).orElse(null);
    if (about == null || about.path("authorization_servers").isEmpty()) {
      // Older servers do not describe themselves. Then the app is its own sign-in server.
      String host = app.getScheme() + "://" + app.getAuthority();
      return new Demand(host, SignInRules.partOf(header, "scope").orElse(null), address);
    }
    return new Demand(
        about.path("authorization_servers").path(0).asString(),
        SignInRules.partOf(header, "scope").orElseGet(() -> scopesIn(about)),
        resourceOf(about, app));
  }

  /** An app may only ask for tokens for itself, never for those of another app. */
  private static String resourceOf(JsonNode about, URI app) {
    String resource = about.path("resource").asString(app.toString());
    boolean isOwn = app.getAuthority().equals(URI.create(resource).getAuthority());
    return isOwn ? resource : app.toString();
  }

  public JsonNode describeServer(String server) {
    return readFirst(WellKnown.ofServer(URI.create(server)))
        // A server that speaks for another one could collect the codes that are meant for that one.
        .filter(
            found -> server.equals(found.path("issuer").asString()) || isSameHost(server, found))
        .orElseThrow(
            () -> new InvalidRequestException("This app does not say where a person can sign in"));
  }

  private static boolean isSameHost(String server, JsonNode found) {
    URI issuer = URI.create(found.path("issuer").asString());
    return URI.create(server).getAuthority().equals(issuer.getAuthority());
  }

  private @Nullable String scopesIn(JsonNode app) {
    List<String> scopes =
        app.path("scopes_supported").valueStream().map(JsonNode::asString).toList();
    return scopes.isEmpty() ? null : String.join(" ", scopes);
  }

  private @Nullable String firstAnswer(String address) {
    try {
      return http.post()
          .uri(URI.create(address))
          .contentType(MediaType.APPLICATION_JSON)
          .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
          .body(HELLO)
          .exchange(
              (request, answer) -> answer.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE));
    } catch (RestClientException silent) {
      throw new InvalidRequestException("The app does not answer at this address");
    }
  }

  private Optional<JsonNode> readFirst(List<String> places) {
    return places.stream().map(this::read).flatMap(Optional::stream).findFirst();
  }

  private Optional<JsonNode> read(String place) {
    URI address = URI.create(place);
    addressCheck.requireOutside(address);
    try {
      return Optional.ofNullable(
          http.get()
              .uri(address)
              .accept(MediaType.APPLICATION_JSON)
              .retrieve()
              .body(JsonNode.class));
    } catch (RestClientException missing) {
      return Optional.empty();
    }
  }
}
