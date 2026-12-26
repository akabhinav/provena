package com.provena.studio.tenant.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.studio.tenant.model.SignInUser;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Keeps the accounts in Keycloak. Its own account there may change people, and nothing else. */
@Component
public class SignInServerClient {

  private static final Logger log = LoggerFactory.getLogger(SignInServerClient.class);
  private static final int MOST_PEOPLE = 500;
  private static final String CERTS = "/protocol/openid-connect/certs";

  private final RestClient http;
  private final String realm;
  private final String clientId;
  private final String clientSecret;

  public SignInServerClient(
      RestClient.Builder builder,
      @Value("${provena.auth.jwks-uri}") String certs,
      @Value("${provena.people.client-id}") String clientId,
      @Value("${provena.people.client-secret}") String clientSecret) {
    JdkClientHttpRequestFactory requests =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
    requests.setReadTimeout(Duration.ofSeconds(10));
    this.http = builder.clone().requestFactory(requests).build();
    this.realm = certs.replace(CERTS, "");
    this.clientId = clientId;
    this.clientSecret = clientSecret;
  }

  public boolean isUsed() {
    return !clientSecret.isBlank();
  }

  public List<SignInUser> findAll(UUID tenantId) {
    String mine = SignInUser.TENANT + ":" + tenantId;
    String query = "?briefRepresentation=false&max=" + MOST_PEOPLE + "&q=" + mine;
    return List.of(read(users(query), SignInUser[].class));
  }

  public SignInUser find(UUID userId) {
    return read(users("/" + userId), SignInUser.class);
  }

  /** Gives the ID of the new account, which is the end of its address. */
  public UUID add(SignInUser user) {
    URI place = send(HttpMethod.POST, users(""), user).getHeaders().getLocation();
    String path = Objects.requireNonNull(place).getPath();
    return UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
  }

  public void save(SignInUser user) {
    send(HttpMethod.PUT, users("/" + user.id()), user);
  }

  public void delete(UUID userId) {
    ask(() ->
        http.delete().uri(users("/" + userId)).headers(this::sign).retrieve().toBodilessEntity());
  }

  /** Ends every open visit of a person who lost access. */
  public void signOut(UUID userId) {
    send(HttpMethod.POST, users("/" + userId + "/logout"), Map.of());
  }

  /** Sends an email with a link that works for three days. There the person chooses a password. */
  public void sendInvitation(UUID userId) {
    String address = users("/" + userId + "/execute-actions-email?lifespan=259200");
    send(HttpMethod.PUT, address, List.of(SignInUser.CHOOSE_PASSWORD));
  }

  public List<String> rolesOf(UUID userId) {
    return readRoles(roles(userId)).stream().map(Role::name).toList();
  }

  public void giveRoles(UUID userId, List<String> names) {
    changeRoles(HttpMethod.POST, userId, roles(userId) + "/available", names);
  }

  public void takeRoles(UUID userId, List<String> names) {
    changeRoles(HttpMethod.DELETE, userId, roles(userId), names);
  }

  /** Keycloak wants its own IDs of the roles, so they are looked up first. */
  private void changeRoles(HttpMethod how, UUID userId, String known, List<String> names) {
    if (!names.isEmpty()) {
      List<Role> chosen =
          readRoles(known).stream().filter(role -> names.contains(role.name())).toList();
      send(how, roles(userId), chosen);
    }
  }

  private List<Role> readRoles(String address) {
    return List.of(read(address, Role[].class));
  }

  private String users(String rest) {
    return realm.replace("/realms/", "/admin/realms/") + "/users" + rest;
  }

  private String roles(UUID userId) {
    return users("/" + userId + "/role-mappings/realm");
  }

  private <T> T read(String address, Class<T> kind) {
    return ask(() ->
        Objects.requireNonNull(http.get().uri(address).headers(this::sign).retrieve().body(kind)));
  }

  private ResponseEntity<Void> send(HttpMethod how, String address, Object body) {
    return ask(() ->
        http.method(how)
            .uri(address)
            .headers(this::sign)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .toBodilessEntity());
  }

  /** People change rarely, so a new token for each call keeps this simple. */
  private void sign(HttpHeaders headers) {
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "client_credentials");
    form.add("client_id", clientId);
    form.add("client_secret", clientSecret);
    Token token =
        http.post()
            .uri(realm + "/protocol/openid-connect/token")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(Token.class);
    headers.setBearerAuth(Objects.requireNonNull(token).value());
  }

  private static <T> T ask(Supplier<T> call) {
    try {
      return call.get();
    } catch (HttpClientErrorException.Conflict taken) {
      throw new ConflictException("email_taken", "This address already has an account");
    } catch (HttpClientErrorException.NotFound missing) {
      throw new NotFoundException("The person");
    } catch (RestClientException failure) {
      log.warn("The sign-in server refused a call: {}", failure.getMessage());
      throw new TryAgainLaterException("The sign-in server does not answer as it should", 30);
    }
  }

  private record Role(String id, String name) {}

  private record Token(@JsonProperty("access_token") String value) {}
}
