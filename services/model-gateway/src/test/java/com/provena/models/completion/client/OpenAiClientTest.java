package com.provena.models.completion.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.Payer;
import com.provena.contract.completion.StopReason;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.GatewaySettings;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.spec.ModelTier;
import com.provena.spec.SpecJson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Talks over real HTTP, in the format that OpenAI documents for its Responses API. */
class OpenAiClientTest {

  private static final String TOOL_CALL =
      """
      {"status":"completed","output":[
        {"type":"reasoning","id":"rs1","summary":[],"encrypted_content":"locked"},
        {"type":"function_call","id":"fc1","call_id":"c1","name":"orders__get","arguments":"{\\"id\\":\\"A1\\"}"}],
       "usage":{"input_tokens":12,"output_tokens":30,"total_tokens":42}}
      """
          .replace("\n", "");

  private final OpenAiClient client = new OpenAiClient(new ProviderHttp(RestClient.builder()));
  private HttpServer server;
  private String answer = TOOL_CALL;
  private JsonNode asked;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/v1/responses", this::reply);
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void itReadsAToolRequestAndAsksOpenAiToKeepNothing() {
    ModelAnswer said = client.ask(openAi(), "gpt", request(List.of(user())));

    assertThat(said.toolRequests()).hasSize(1);
    assertThat(said.toolRequests().getFirst().id()).isEqualTo("c1");
    assertThat(said.toolRequests().getFirst().name()).isEqualTo("orders.get");
    assertThat(said.toolRequests().getFirst().arguments()).containsEntry("id", "A1");
    assertThat(said.outputTokens()).isEqualTo(30);
    assertThat(asked.path("store").asBoolean(true)).isFalse();
    assertThat(asked.at("/reasoning/effort").asString()).isEqualTo("low");
    assertThat(asked.path("max_output_tokens").asInt()).isEqualTo(4_100);
    assertThat(asked.at("/tools/0/name").asString()).isEqualTo("orders__get");
  }

  @Test
  void whatTheModelThoughtGoesBackToTheSameModelOnly() {
    ToolRequest wanted =
        client.ask(openAi(), "gpt", request(List.of(user()))).toolRequests().getFirst();
    List<ChatMessage> talk =
        List.of(
            user(),
            new ChatMessage(ChatMessage.Role.ASSISTANT, "", List.of(wanted), null),
            new ChatMessage(ChatMessage.Role.TOOL, "{}", null, "c1"));

    client.ask(openAi(), "gpt", request(talk));
    assertThat(typesOf(asked.path("input")))
        .containsExactly("user", "reasoning", "function_call", "function_call_output");
    assertThat(asked.at("/input/1/encrypted_content").asString()).isEqualTo("locked");

    client.ask(openAi(), "another", request(talk));
    assertThat(typesOf(asked.path("input")))
        .containsExactly("user", "function_call", "function_call_output");
  }

  @Test
  void aStreamIsHeardWordByWord() {
    answer =
        """
        data: {"type":"response.output_text.delta","delta":"Hel"}

        data: {"type":"response.output_text.delta","delta":"lo"}

        data: {"type":"response.completed","response":{"status":"completed","output":[{"type":"message","content":[{"type":"output_text","text":"Hello"}]}],"usage":{"input_tokens":1,"output_tokens":2}}}

        """;
    StringBuilder heard = new StringBuilder();
    AnswerListener listener =
        new AnswerListener() {
          @Override
          public void onText(String piece) {
            heard.append(piece);
          }

          @Override
          public void onStartAgain() {
            heard.setLength(0);
          }
        };

    ModelAnswer said = client.ask(openAi(), "gpt", request(List.of(user())), listener);

    assertThat(heard).hasToString("Hello");
    assertThat(said.text()).isEqualTo("Hello");
    assertThat(asked.path("stream").asBoolean()).isTrue();
  }

  @Test
  void anUnfinishedAnswerHasNoToolRequests() {
    answer =
        TOOL_CALL.replace(
            "\"status\":\"completed\"",
            "\"status\":\"incomplete\",\"incomplete_details\":{\"reason\":\"max_output_tokens\"}");

    ModelAnswer said = client.ask(openAi(), "gpt", request(List.of(user())));

    assertThat(said.stop()).isEqualTo(StopReason.TOO_LONG);
    assertThat(said.toolRequests()).isEmpty();
  }

  @Test
  void aFailedAnswerLetsAnotherProviderTry() {
    answer = "{\"status\":\"failed\"}";
    CompletionRequest request = request(List.of(user()));

    assertThatThrownBy(() -> client.ask(openAi(), "gpt", request))
        .isInstanceOfSatisfying(
            ProviderException.class,
            error -> assertThat(error.kind()).isEqualTo(ProviderException.Kind.USE_ANOTHER));
  }

  private static List<String> typesOf(JsonNode items) {
    List<String> types = new ArrayList<>();
    items.forEach(item -> types.add(item.path("type").asString(item.path("role").asString(""))));
    return types;
  }

  private static ChatMessage user() {
    return new ChatMessage(ChatMessage.Role.USER, "Where is A1?", null, null);
  }

  private static CompletionRequest request(List<ChatMessage> talk) {
    return new CompletionRequest(
        new Payer(null, null, null, null),
        CompletionRequest.Purpose.STUDIO,
        ModelTier.BALANCED,
        null,
        talk,
        List.of(new ToolOffer("orders.get", "Reads an order", Map.of("type", "object"))),
        null,
        100,
        "USD",
        0);
  }

  private ProviderSettings openAi() {
    ProviderSettings real = GatewaySettings.with(Map.of()).providers().get("openai");
    return new ProviderSettings(real.kind(), address(), "key", 1, false, real.request(), null);
  }

  private String address() {
    return "http://localhost:" + server.getAddress().getPort() + "/v1";
  }

  private void reply(HttpExchange exchange) throws IOException {
    asked = SpecJson.MAPPER.readTree(exchange.getRequestBody().readAllBytes());
    byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
    String type = answer.startsWith("data:") ? "text/event-stream" : "application/json";
    exchange.getResponseHeaders().set("Content-Type", type);
    exchange.sendResponseHeaders(200, bytes.length);
    exchange.getResponseBody().write(bytes);
    exchange.close();
  }
}
