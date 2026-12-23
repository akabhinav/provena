package com.provena.models.completion.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.models.completion.model.ModelSettings.CatalogModel;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModelSettingsTest {

  private static final String DEEPSEEK = "deepseekv4.1-flash-1214";
  private static final Map<String, String> SIMULATOR =
      Map.of(
          "SECOND_PROVIDER_URL", "http://localhost:9100/v1",
          "SECOND_PROVIDER_API_KEY", "local",
          "SECOND_PROVIDER_IS_PRACTICE", "true",
          "SECOND_PROVIDER_BALANCED_MODEL", "simulated-balanced");

  @Test
  void aSarvamKeyIsEnoughToUseDeepSeekForEveryTier() {
    ModelSettings settings = GatewaySettings.with(Map.of("SARVAM_API_KEY", "key"));

    assertThat(settings.usableModels()).hasSize(3);
    assertThat(names(settings.usableModels())).containsOnly(DEEPSEEK);
    assertThat(settings.usableModels().getFirst().outputPrice())
        .isEqualByComparingTo(new BigDecimal("0.63"));
  }

  @Test
  void withoutAKeyOnlyTheSimulatorAnswers() {
    ModelSettings settings = GatewaySettings.with(SIMULATOR);

    assertThat(names(settings.modelsForNewWork())).containsExactly("simulated-balanced");
  }

  @Test
  void theSimulatorNeverHidesTheMistakesOfARealModel() {
    Map<String, String> both = new HashMap<>(SIMULATOR);
    both.put("SARVAM_API_KEY", "key");
    ModelSettings settings = GatewaySettings.with(both);

    assertThat(names(settings.modelsForNewWork())).containsOnly(DEEPSEEK);
    // Agents that went live with the simulator still need it.
    assertThat(names(settings.usableModels())).contains("simulated-balanced");
  }

  private static List<String> names(List<CatalogModel> models) {
    return models.stream().map(CatalogModel::id).toList();
  }
}
