package com.provena.tools.call.client;

import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.http.OutsideHttp;
import com.provena.platform.secret.SecretBox;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Connection.Login;
import com.provena.tools.connection.model.FreshTokens;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Turns a locked secret into the headers for one request. Secrets never leave this service. */
@Component
public class CredentialBroker {

  private static final Duration LONGEST_CALL = Duration.ofSeconds(10);
  private static final Duration EARLY = Duration.ofSeconds(30);

  private final SecretBox secretBox;
  private final OutsideAddressCheck addressCheck;
  private final RestClient http;
  private final FreshTokens freshTokens;
  private final Map<UUID, ShortToken> tokens = new ConcurrentHashMap<>();

  public CredentialBroker(
      SecretBox secretBox,
      OutsideAddressCheck addressCheck,
      OutsideHttp outsideHttp,
      FreshTokens freshTokens) {
    this.secretBox = secretBox;
    this.addressCheck = addressCheck;
    this.http = outsideHttp.client(LONGEST_CALL);
    this.freshTokens = freshTokens;
  }

  public Map<String, String> headersFor(UUID tenantId, Connection connection) {
    if (connection.kind() == Connection.Kind.SANDBOX) {
      return Map.of();
    }
    // Checked before every call, because a name can start to point somewhere else.
    addressCheck.requireOutside(URI.create(connection.address()));
    Login login = connection.login();
    return switch (login.method()) {
      case NONE -> Map.of();
      case API_KEY ->
          Map.of(
              login.header() == null ? "X-Api-Key" : login.header(), secret(tenantId, connection));
      case BEARER -> Map.of("Authorization", "Bearer " + secret(tenantId, connection));
      case OAUTH_CLIENT -> Map.of("Authorization", "Bearer " + shortToken(tenantId, connection));
      case SIGN_IN ->
          Map.of("Authorization", "Bearer " + freshTokens.accessToken(tenantId, connection));
    };
  }

  private String secret(UUID tenantId, Connection connection) {
    return secretBox.unlockText(tenantId, connection.lockedSecret());
  }

  private String shortToken(UUID tenantId, Connection connection) {
    ShortToken saved = tokens.get(connection.connectionId());
    if (saved != null && saved.expiresAt().isAfter(Instant.now().plus(EARLY))) {
      return saved.value();
    }
    ShortToken fresh = fetchToken(tenantId, connection);
    tokens.put(connection.connectionId(), fresh);
    return fresh.value();
  }

  private ShortToken fetchToken(UUID tenantId, Connection connection) {
    addressCheck.requireOutside(URI.create(connection.login().tokenUrl()));
    LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "client_credentials");
    form.add("client_id", connection.login().clientId());
    form.add("client_secret", secret(tenantId, connection));
    JsonNode answer =
        http.post()
            .uri(connection.login().tokenUrl())
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(JsonNode.class);
    Instant expiresAt = Instant.now().plusSeconds(answer.path("expires_in").asLong(60));
    return new ShortToken(answer.path("access_token").asString(), expiresAt);
  }

  private record ShortToken(String value, Instant expiresAt) {}
}
