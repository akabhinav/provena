package com.provena.models.completion.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.Payer;
import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.models.completion.model.GatewaySettings;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.models.completion.rules.PriceRules;
import com.provena.spec.ModelTier;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.web.client.RestClient;

/**
 * Asks every real model that has a key. Only "make check-models" runs it, because it costs money.
 */
@EnabledIfEnvironmentVariable(named = "CHECK_REAL_MODELS", matches = "true")
class RealModelTest {

  private static final ToolOffer STOCK =
      new ToolOffer(
          "stock.get",
          "Says how many pieces of a product are in stock",
          Map.of(
              "type", "object",
              "properties", Map.of("product", Map.of("type", "string")),
              "required", List.of("product")));

  private final ModelSettings settings = GatewaySettings.with(System.getenv());
  private final Map<String, ProviderClient> clients =
      Stream.of(httpClients(new ProviderHttp(RestClient.builder())))
          .collect(Collectors.toMap(ProviderClient::kind, client -> client));

  static List<CatalogModel> realModels() {
    ModelSettings settings = GatewaySettings.with(System.getenv());
    Map<String, CatalogModel> each = new LinkedHashMap<>();
    settings.modelsForNewWork().stream()
        .filter(model -> !settings.providers().get(model.provider()).practice())
        .forEach(model -> each.putIfAbsent(model.id(), model));
    assertThat(each.values())
        .as("No real model has a key yet. docs/real-models.md says how to add one")
        .isNotEmpty();
    return List.copyOf(each.values());
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("realModels")
  void itUsesAToolAndReadsTheResult(CatalogModel model) {
    List<ChatMessage> talk = new ArrayList<>();
    talk.add(message(ChatMessage.Role.SYSTEM, "You help in a warehouse. Look up every number."));
    talk.add(message(ChatMessage.Role.USER, "How many lamps do we have?"));

    ModelAnswer first = ask(model, talk, null);
    assertThat(first.toolRequests()).as("It should look up the number").hasSize(1);
    ToolRequest request = first.toolRequests().getFirst();
    assertThat(request.name()).isEqualTo("stock.get");
    assertThat(request.arguments()).containsKey("product");

    talk.add(new ChatMessage(ChatMessage.Role.ASSISTANT, first.text(), List.of(request), null));
    talk.add(new ChatMessage(ChatMessage.Role.TOOL, "{\"pieces\":4711}", null, request.id()));
    ModelAnswer second = ask(model, talk, null);
    assertThat(second.text().replaceAll("\\D", "")).as("The answer").contains("4711");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("realModels")
  void itFillsInAFormWhenItMust(CatalogModel model) {
    List<ChatMessage> talk = List.of(message(ChatMessage.Role.USER, "We talked about lamps."));

    assertThat(ask(model, talk, "stock.get").toolRequests()).hasSize(1);
  }

  private ModelAnswer ask(CatalogModel model, List<ChatMessage> talk, @Nullable String mustUse) {
    ProviderSettings provider = settings.providers().get(model.provider());
    CompletionRequest request =
        new CompletionRequest(
            new Payer(null, null, null, null),
            CompletionRequest.Purpose.STUDIO,
            ModelTier.BALANCED,
            null,
            talk,
            List.of(STOCK),
            mustUse,
            1_000,
            "USD",
            0);
    ModelAnswer answer = clients.get(provider.kind()).ask(provider, model.id(), request);
    System.out.printf(
        "%s at %s answered: %d tokens in, %d out, %s USD%n",
        model.id(),
        model.provider(),
        answer.inputTokens(),
        answer.outputTokens(),
        PriceRules.cost(model, answer, BigDecimal.ONE).toPlainString());
    return answer;
  }

  private static ProviderClient[] httpClients(ProviderHttp http) {
    return new ProviderClient[] {
      new AnthropicClient(http), new OpenAiClient(http), new OpenAiStyleClient(http)
    };
  }

  private static ChatMessage message(ChatMessage.Role role, String text) {
    return new ChatMessage(role, text, null, null);
  }
}
