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

/** Talks over real HTTP, with the settings that the gateway starts with. */
class OpenAiStyleClientTest {

  private static final String TOOL_CALL =
      """
      {"choices":[{"finish_reason":"%s","message":{"role":"assistant","content":null,"reasoning_content":null,
        "tool_calls":[{"id":"c1","type":"function",
                       "function":{"name":"orders__get","arguments":"{\\"id\\":\\"A1\\"}"}}]}}],
       "usage":{"prompt_tokens":12,"completion_tokens":3,"total_tokens":15,"prompt_tokens_details":null}}
      """;

  private final OpenAiStyleClient client =
      new OpenAiStyleClient(new ProviderHttp(RestClient.builder()));
  private HttpServer server;
  private int status = 200;
  private String answer = TOOL_CALL.formatted("tool_calls");
  private JsonNode asked;
  private String login;
  private String length;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/v2/chat/completions", this::reply);
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  @Test
  void sarvamGetsTheFieldsThatItKnows() {
    ModelAnswer got = client.ask(sarvam(), "deepseekv4.1-flash-1214", request(8_000));

    assertThat(login).isEqualTo("Bearer key");
    assertThat(length).isNotNull();
    assertThat(asked.path("max_tokens").asInt()).isEqualTo(4096);
    assertThat(asked.has("max_completion_tokens")).isFalse();
    assertThat(asked.path("reasoning_effort").asString()).isEqualTo("none");
    assertThat(asked.path("parallel_tool_calls").asBoolean(true)).isFalse();
    assertThat(asked.at("/tool_choice/function/name").asString()).isEqualTo("orders__get");
    assertThat(got.toolRequests())
        .containsExactly(new ToolRequest("c1", "orders.get", Map.of("id", "A1")));
    assertThat(got.text()).isEmpty();
    assertThat(got.inputTokens()).isEqualTo(12);
  }

  @Test
  void aShortAnswerKeepsItsOwnLimit() {
    client.ask(sarvam(), "deepseekv4.1-flash-1214", request(300));

    assertThat(asked.path("max_tokens").asInt()).isEqualTo(300);
  }

  @Test
  void otherProvidersGetTheUsualFields() {
    client.ask(
        new ProviderSettings("openai", address(), "key", 1, false, null, null), "m", request(100));

    assertThat(asked.path("max_completion_tokens").asInt()).isEqualTo(100);
    assertThat(asked.has("reasoning_effort")).isFalse();
  }

  @Test
  void anAnswerInPiecesIsTheSameAsOneInOnePiece() {
    answer =
        """
        data: {"choices":[{"delta":{"role":"assistant","content":"Your order "}}]}

        data: {"choices":[{"delta":{"content":"is here."}}]}

        data: {"choices":[{"delta":{},"finish_reason":"stop"}]}

        data: {"choices":[],"usage":{"prompt_tokens":12,"completion_tokens":5}}

        data: [DONE]
        """;
    List<String> heard = new ArrayList<>();

    ModelAnswer got = client.ask(sarvam(), "m", request(100), listenerFor(heard));

    assertThat(heard).containsExactly("Your order ", "is here.");
    assertThat(asked.at("/stream_options/include_usage").asBoolean(false)).isTrue();
    assertThat(got)
        .isEqualTo(new ModelAnswer("Your order is here.", List.of(), StopReason.FINISHED, 12, 5));
  }

  @Test
  void aToolRequestInPiecesIsPutTogether() {
    answer =
        """
        data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"c1","function":{"name":"orders__get","arguments":""}}]}}]}

        data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"{\\"id\\":"}}]}}]}

        data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"\\"A1\\"}"}}]},"finish_reason":"tool_calls"}]}
        """;

    ModelAnswer got = client.ask(sarvam(), "m", request(100), listenerFor(new ArrayList<>()));

    assertThat(got.toolRequests())
        .containsExactly(new ToolRequest("c1", "orders.get", Map.of("id", "A1")));
  }

  @Test
  void aStreamThatNeverEndsProperlyCountsAsCutOff() {
    answer = "data: {\"choices\":[{\"delta\":{\"content\":\"Your ord\"}}]}\n";

    ModelAnswer got = client.ask(sarvam(), "m", request(100), listenerFor(new ArrayList<>()));

    assertThat(got.stop()).isEqualTo(StopReason.TOO_LONG);
  }

  @Test
  void aCutOffAnswerNeverCarriesAToolRequest() {
    answer = TOOL_CALL.formatted("length");

    ModelAnswer got = client.ask(sarvam(), "deepseekv4.1-flash-1214", request(100));

    assertThat(got.stop()).isEqualTo(StopReason.TOO_LONG);
    assertThat(got.toolRequests()).isEmpty();
  }

  @Test
  void anEmptyAccountSaysSoAndLetsAnotherProviderTry() {
    status = 402;
    answer = "{\"error\":{\"message\":\"secret words of the prompt\"}}";

    assertThatThrownBy(() -> client.ask(sarvam(), "deepseekv4.1-flash-1214", request(100)))
        .isInstanceOfSatisfying(
            ProviderException.class,
            error -> {
              assertThat(error.kind()).isEqualTo(ProviderException.Kind.USE_ANOTHER);
              assertThat(error).hasMessageContaining("no money left");
              assertThat(error.getMessage()).doesNotContain("secret words");
            });
  }

  private static AnswerListener listenerFor(List<String> heard) {
    return new AnswerListener() {
      @Override
      public void onText(String piece) {
        heard.add(piece);
      }

      @Override
      public void onStartAgain() {
        heard.clear();
      }
    };
  }

  private ProviderSettings sarvam() {
    ProviderSettings real =
        GatewaySettings.with(Map.of("SARVAM_API_KEY", "key")).providers().get("sarvam");
    return new ProviderSettings(
        real.kind(), address(), real.apiKey(), real.tokensPerMinute(), false, real.request(), null);
  }

  private String address() {
    return "http://localhost:" + server.getAddress().getPort() + "/v2";
  }

  private void reply(HttpExchange exchange) throws IOException {
    login = exchange.getRequestHeaders().getFirst("Authorization");
    length = exchange.getRequestHeaders().getFirst("Content-Length");
    asked = SpecJson.MAPPER.readTree(exchange.getRequestBody().readAllBytes());
    byte[] body = answer.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, body.length);
    exchange.getResponseBody().write(body);
    exchange.close();
  }

  private CompletionRequest request(int longestAnswer) {
    return new CompletionRequest(
        new Payer(null, null, null, null),
        CompletionRequest.Purpose.STUDIO,
        ModelTier.BALANCED,
        null,
        List.of(new ChatMessage(ChatMessage.Role.USER, "hi", null, null)),
        List.of(new ToolOffer("orders.get", "Reads an order", Map.of("type", "object"))),
        "orders.get",
        longestAnswer,
        "USD",
        0);
  }
}
