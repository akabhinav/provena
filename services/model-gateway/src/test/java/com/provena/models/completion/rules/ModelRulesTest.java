package com.provena.models.completion.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionRequest.Purpose;
import com.provena.contract.completion.Payer;
import com.provena.models.completion.model.ModelRoute;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.spec.ModelTier;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ModelRulesTest {

  private static final ModelRoute MAIN = model("main", ModelTier.BALANCED);
  private static final ModelRoute SECOND = model("second", ModelTier.BALANCED);
  private static final ModelRoute SMALL = model("small", ModelTier.FAST);
  private static final List<ModelRoute> ALL = List.of(MAIN, SECOND, SMALL);

  @Test
  void aLiveRunNeverUsesAnUntestedModel() {
    assertThat(ModelRules.candidates(request(Purpose.LIVE, 0), ALL, Set.of("second")))
        .containsExactly(SECOND);
    assertThat(ModelRules.candidates(request(Purpose.LIVE, 0), ALL, Set.of())).isEmpty();
  }

  @Test
  void testRunsTakeTurnsSoThatTheFallbackIsTestedToo() {
    assertThat(ModelRules.candidates(request(Purpose.TEST, 0), ALL, Set.of()))
        .containsExactly(MAIN);
    assertThat(ModelRules.candidates(request(Purpose.TEST, 2), ALL, Set.of()))
        .containsExactly(SMALL);
  }

  private static CompletionRequest request(Purpose purpose, int rehearsal) {
    return new CompletionRequest(
        new Payer(null, null, null, null),
        purpose,
        ModelTier.BALANCED,
        ModelTier.FAST,
        List.of(),
        List.of(),
        null,
        10,
        "USD",
        rehearsal);
  }

  private static ModelRoute model(String id, ModelTier tier) {
    CatalogModel model = new CatalogModel(id, "provider", tier, BigDecimal.ONE, BigDecimal.TEN);
    ProviderSettings provider = new ProviderSettings("openai", "", "", 1, false, null, null);
    return new ModelRoute(model, provider, "provider", false);
  }
}
