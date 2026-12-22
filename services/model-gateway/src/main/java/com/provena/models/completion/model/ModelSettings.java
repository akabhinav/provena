package com.provena.models.completion.model;

import com.provena.spec.ModelTier;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The providers, models and prices this gateway knows. Changing a model is a change of settings.
 */
@ConfigurationProperties("provena.models")
public record ModelSettings(
    String priceCurrency,
    Map<String, BigDecimal> exchangeRates,
    Map<String, ProviderSettings> providers,
    List<CatalogModel> catalog,
    EmbeddingSettings embedding,
    TokenLimits standardLimits) {

  /** One company or server that runs models. */
  public record ProviderSettings(String kind, String address, String apiKey, long tokensPerMinute) {
    public boolean isSetUp() {
      return !address.isBlank() && !apiKey.isBlank();
    }
  }

  /** One model and its prices for a million tokens. */
  public record CatalogModel(
      String id, String provider, ModelTier tier, BigDecimal inputPrice, BigDecimal outputPrice) {}

  /** The one model that turns text into vectors. Changing it means rebuilding every snapshot. */
  public record EmbeddingSettings(String address, String apiKey, String model, int dimensions) {}

  /** How many tokens a tenant and each of its agents may use. */
  public record TokenLimits(
      long tenantTokensPerDay, long tenantTokensPerMinute, long agentTokensPerDay) {}

  public List<CatalogModel> usableModels() {
    return catalog.stream()
        .filter(model -> !model.id().isBlank())
        .filter(model -> providers.get(model.provider()).isSetUp())
        .toList();
  }
}
