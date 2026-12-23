package com.provena.tools.call.client;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.http.OutsideHttp;
import com.provena.spec.SpecJson;
import com.provena.tools.call.client.AppLookup.Answer;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.rules.OtherAgentRules;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

/** Talks to agents of other platforms through the Agent2Agent protocol. */
@Component
public class OtherAgentClient implements AppClient {

  private static final String CARD = "/.well-known/agent-card.json";
  private static final Duration LONGEST_CALL = Duration.ofSeconds(10);

  /** After this time the agent gets the task ID, and can look again later. */
  private static final Duration LONGEST_WAIT = Duration.ofSeconds(12);

  private static final Duration BETWEEN_LOOKS = Duration.ofMillis(700);

  private final CredentialBroker credentialBroker;
  private final RestClient http;

  public OtherAgentClient(CredentialBroker credentialBroker, OutsideHttp outsideHttp) {
    this.credentialBroker = credentialBroker;
    this.http = outsideHttp.client(LONGEST_CALL);
  }

  @Override
  public Connection.Kind kind() {
    return Connection.Kind.A2A;
  }

  public List<Tool> listTools(UUID tenantId, Connection connection) {
    String address = connection.address().replaceFirst("/+$", "");
    Map<String, String> headers = credentialBroker.headersFor(tenantId, connection);
    try {
      String card =
          http.get()
              .uri(URI.create(address.endsWith(".json") ? address : address + CARD))
              .headers(all -> headers.forEach(all::set))
              .retrieve()
              .body(String.class);
      return OtherAgentRules.toolsIn(
          SpecJson.MAPPER.readTree(card),
          connection,
          place -> isSameHost(place, connection.address()));
    } catch (RestClientException | JacksonException | IllegalArgumentException unreadable) {
      throw new InvalidRequestException("There is no readable agent card at this address");
    }
  }

  @Override
  public AppResult send(Connection connection, PreparedCall call) {
    String version = call.tool().route().method();
    Map<String, Object> arguments = call.request().arguments();
    if (OtherAgentRules.CHECK.equals(call.tool().route().remoteName())) {
      String taskId = String.valueOf(arguments.get("task_id"));
      return resultOf(ask(connection, call, OtherAgentRules.checkRequest(version, taskId)));
    }
    // The ID comes from the call, so the other agent can see that a second try is the same message.
    UUID messageId =
        UUID.nameUUIDFromBytes(call.request().callId().getBytes(StandardCharsets.UTF_8));
    return waitForEnd(
        connection,
        call,
        ask(connection, call, OtherAgentRules.askRequest(version, messageId, arguments)));
  }

  /** The protocol cannot look up a message whose answer got lost, so a person has to look. */
  @Override
  public AppLookup lookUp(Connection connection, PreparedCall call) {
    return AppLookup.of(Answer.CANNOT_TELL);
  }

  private AppResult waitForEnd(Connection connection, PreparedCall call, Reply first) {
    Reply reply = first;
    Instant end = Instant.now().plus(LONGEST_WAIT);
    while (reply.answer() != null
        && reply.answer().isStillWorking()
        && Instant.now().isBefore(end)) {
      pause();
      Reply next = lookAgain(connection, call, reply);
      if (next.answer() == null) {
        break;
      }
      reply = next;
    }
    return resultOf(reply);
  }

  /** The task is known to exist, so a failed look only means that we know nothing newer. */
  private Reply lookAgain(Connection connection, PreparedCall call, Reply last) {
    try {
      String version = call.tool().route().method();
      return ask(connection, call, OtherAgentRules.checkRequest(version, last.answer().taskId()));
    } catch (OutcomeUnknownException noAnswer) {
      return last;
    }
  }

  private Reply ask(Connection connection, PreparedCall call, Map<String, Object> body) {
    Map<String, String> headers = credentialBroker.headersFor(call.tenantId(), connection);
    try {
      String text =
          http.post()
              .uri(URI.create(call.tool().route().path()))
              .headers(all -> headers.forEach(all::set))
              .header("A2A-Version", call.tool().route().method())
              .contentType(MediaType.APPLICATION_JSON)
              .body(SpecJson.write(body))
              .retrieve()
              .body(String.class);
      JsonNode answer = SpecJson.MAPPER.readTree(text);
      return answer.has("error")
          ? new Reply(null, answer.path("error").path("message").asString("no reason"))
          : new Reply(OtherAgentRules.read(answer.path("result")), null);
    } catch (HttpClientErrorException refused) {
      return new Reply(null, "it answered " + refused.getStatusCode().value());
    } catch (RestClientException | JacksonException broken) {
      throw new OutcomeUnknownException(connection.name());
    }
  }

  private static AppResult resultOf(Reply reply) {
    if (reply.answer() == null) {
      return AppResult.refused("The other agent refused this: " + reply.problem());
    }
    return reply.answer().isRefused()
        ? AppResult.refused("The other agent did not finish: " + reply.answer().text())
        : AppResult.done(reply.answer().asResult());
  }

  /** A card must not send our secret to another host. */
  static boolean isSameHost(String address, String known) {
    try {
      URI one = URI.create(address);
      URI other = URI.create(known);
      return one.getScheme() != null
          && one.getScheme().equals(other.getScheme())
          && one.getAuthority() != null
          && one.getAuthority().equalsIgnoreCase(other.getAuthority());
    } catch (IllegalArgumentException notAnAddress) {
      return false;
    }
  }

  private static void pause() {
    try {
      Thread.sleep(BETWEEN_LOOKS);
    } catch (InterruptedException stopped) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("The service stops", stopped);
    }
  }

  private record Reply(OtherAgentRules.@Nullable Answer answer, @Nullable String problem) {}
}
