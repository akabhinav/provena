package com.provena.models.completion.model;

import com.provena.spec.ModelTier;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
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

  /** One company or server that runs models. A practice one only imitates a model. */
  public record ProviderSettings(
      String kind,
      String address,
      String apiKey,
      long tokensPerMinute,
      boolean practice,
      @Nullable RequestStyle request) {

    public ProviderSettings {
      request = request == null ? RequestStyle.STANDARD : request;
    }

    public boolean isSetUp() {
      return !address.isBlank() && !apiKey.isBlank();
    }
  }

  /**
   * Where a provider with an OpenAI-style API differs from OpenAI: the field for the longest
   * answer, the most it accepts there (0 means no such limit), and fields to send with every
   * question.
   */
  public record RequestStyle(
      @Nullable String lengthField, int longestAnswer, @Nullable Map<String, Object> alwaysSend) {

    static final RequestStyle STANDARD = new RequestStyle(null, 0, null);

    public RequestStyle {
      lengthField = lengthField == null ? "max_completion_tokens" : lengthField;
      alwaysSend = alwaysSend == null ? Map.of() : alwaysSend;
    }

    public int lengthFor(int wanted) {
      return longestAnswer > 0 ? Math.min(wanted, longestAnswer) : wanted;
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

  /**
   * The models for tests and for work in the studio. Once a real model is set up, a practice model
   * may not hide its mistakes. Versions that were tested with the practice model still run on it.
   */
  public List<CatalogModel> modelsForNewWork() {
    List<CatalogModel> usable = usableModels();
    List<CatalogModel> real =
        usable.stream().filter(model -> !providers.get(model.provider()).practice()).toList();
    return real.isEmpty() ? usable : real;
  }
}
