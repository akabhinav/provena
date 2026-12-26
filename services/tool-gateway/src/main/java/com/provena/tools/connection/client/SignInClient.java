package com.provena.tools.connection.client;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.http.OutsideHttp;
import com.provena.tools.connection.client.AppDescriptionClient.Demand;
import com.provena.tools.connection.model.AppTokens;
import com.provena.tools.connection.model.NewSignIn.Registration;
import com.provena.tools.connection.model.SignInPlace;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** Talks to the sign-in servers of apps: introduces us, and changes codes into tokens. */
@Component
public class SignInClient {

  private static final Duration LONGEST_CALL = Duration.ofSeconds(10);

  private final AppDescriptionClient descriptions;
  private final OutsideAddressCheck addressCheck;
  private final RestClient http;
  private final String studioUrl;

  public SignInClient(
      AppDescriptionClient descriptions,
      OutsideAddressCheck addressCheck,
      OutsideHttp outsideHttp,
      @Value("${provena.studio-url}") String studioUrl) {
    this.descriptions = descriptions;
    this.addressCheck = addressCheck;
    this.http = outsideHttp.client(LONGEST_CALL);
    this.studioUrl = studioUrl;
  }

  /** Where the app sends a person back to. */
  public String back() {
    return studioUrl + "/tools/signed-in";
  }

  /** Who we are at a sign-in server. */
  public record Introduced(SignInPlace place, @Nullable String clientSecret) {}

  /** Asks an MCP server for everything. Some companies have registered us there already. */
  public Introduced introduce(String address, @Nullable Registration own) {
    Demand demand = descriptions.demandOf(address);
    JsonNode server = descriptions.describeServer(demand.server());
    if (!server.path("code_challenge_methods_supported").toString().contains("S256")) {
      throw new InvalidRequestException("The sign-in of this app is not safe enough (no PKCE)");
    }
    String signInUrl = server.path("authorization_endpoint").asString();
    String tokenUrl = server.path("token_endpoint").asString();
    addressCheck.requireOutside(URI.create(signInUrl));
    addressCheck.requireOutside(URI.create(tokenUrl));
    Client client = own == null ? register(server) : new Client(own.clientId(), own.clientSecret());
    String scope = own != null && own.scope() != null ? own.scope() : demand.scope();
    SignInPlace place =
        new SignInPlace(
            signInUrl,
            tokenUrl,
            client.id(),
            scope,
            demand.resource(),
            server.path("issuer").asString(null),
            server.path("authorization_response_iss_parameter_supported").asBoolean(false));
    return new Introduced(place, client.secret());
  }

  public AppTokens fetch(
      SignInPlace place, @Nullable String clientSecret, String code, String proof) {
    LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "authorization_code");
    form.add("code", code);
    form.add("redirect_uri", back());
    form.add("code_verifier", proof);
    return ask(place, clientSecret, form)
        .map(answer -> tokensIn(answer, clientSecret, null))
        .orElseThrow(() -> new InvalidRequestException("The app did not accept this sign-in"));
  }

  /**
   * Nothing comes back when the app has taken the rights away. Then a person must sign in again.
   */
  public Optional<AppTokens> refresh(SignInPlace place, AppTokens old) {
    if (old.refreshToken() == null) {
      return Optional.empty();
    }
    LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "refresh_token");
    form.add("refresh_token", old.refreshToken());
    return ask(place, old.clientSecret(), form)
        .map(answer -> tokensIn(answer, old.clientSecret(), old.refreshToken()));
  }

  private record Client(String id, @Nullable String secret) {}

  private Client register(JsonNode server) {
    String address = server.path("registration_endpoint").asString("");
    if (address.isEmpty()) {
      return hosted(server);
    }
    addressCheck.requireOutside(URI.create(address));
    try {
      JsonNode known =
          http.post()
              .uri(URI.create(address))
              .contentType(MediaType.APPLICATION_JSON)
              .body(describeUs(server))
              .retrieve()
              .body(JsonNode.class);
      return new Client(
          known.path("client_id").asString(), known.path("client_secret").asString(null));
    } catch (RestClientException refused) {
      throw new InvalidRequestException(
          "This app did not accept Provena by itself. Register Provena there and enter its client ID");
    }
  }

  private Map<String, Object> describeUs(JsonNode server) {
    String known = server.path("token_endpoint_auth_methods_supported").toString();
    boolean wantsSecret = known.contains("client_secret_post") && !known.contains("\"none\"");
    boolean isLocal = studioUrl.startsWith("http://localhost");
    return Map.of(
        "client_name",
        "Provena",
        "client_uri",
        studioUrl,
        "redirect_uris",
        List.of(back()),
        "grant_types",
        List.of("authorization_code", "refresh_token"),
        "response_types",
        List.of("code"),
        "token_endpoint_auth_method",
        wantsSecret ? "client_secret_post" : "none",
        "application_type",
        isLocal ? "native" : "web");
  }

  /**
   * The newer way: our name is the address of a file about us. The app must be able to read that
   * file, and a studio inside a company network cannot be read. So this is the second choice.
   */
  private Client hosted(JsonNode server) {
    boolean isPossible = server.path("client_id_metadata_document_supported").asBoolean(false);
    if (!isPossible || !studioUrl.startsWith("https://")) {
      throw new InvalidRequestException(
          "Register Provena at this app first, and enter the client ID that you get there");
    }
    return new Client(studioUrl + "/oauth/client.json", null);
  }

  private Optional<JsonNode> ask(
      SignInPlace place, @Nullable String clientSecret, LinkedMultiValueMap<String, String> form) {
    addressCheck.requireOutside(URI.create(place.tokenUrl()));
    form.add("client_id", place.clientId());
    if (clientSecret != null) {
      form.add("client_secret", clientSecret);
    }
    if (place.resource() != null) {
      form.add("resource", place.resource());
    }
    try {
      return Optional.ofNullable(
              http.post()
                  .uri(URI.create(place.tokenUrl()))
                  .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                  .accept(MediaType.APPLICATION_JSON)
                  .body(form)
                  .retrieve()
                  .body(JsonNode.class))
          // Some apps say no with the status of a yes.
          .filter(answer -> answer.path("access_token").isString());
    } catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Unauthorized ended) {
      return Optional.empty();
    }
  }

  private AppTokens tokensIn(
      JsonNode answer, @Nullable String clientSecret, @Nullable String oldRefreshToken) {
    long seconds = answer.path("expires_in").asLong(0);
    return new AppTokens(
        clientSecret,
        answer.path("access_token").asString(),
        answer.path("refresh_token").asString(oldRefreshToken),
        seconds > 0 ? Instant.now().plusSeconds(seconds) : null);
  }
}
