package com.provena.models.embedding.service;

import com.provena.contract.completion.Payer;
import com.provena.contract.completion.Usage;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.repository.UsageRepository;
import com.provena.models.embedding.client.EmbeddingClient;
import com.provena.models.embedding.model.Embeddings;
import com.provena.platform.error.ConflictException;
import com.provena.spec.ModelTier;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Embeds a batch of texts and records its cost. */
@Service
public class EmbedTextService {

  private final EmbeddingClient embeddingClient;
  private final UsageRepository usageRepository;
  private final ModelSettings settings;

  public EmbedTextService(
      EmbeddingClient embeddingClient, UsageRepository usageRepository, ModelSettings settings) {
    this.embeddingClient = embeddingClient;
    this.usageRepository = usageRepository;
    this.settings = settings;
  }

  public Embeddings embed(UUID tenantId, List<String> texts) {
    if (settings.embedding().address().isBlank()) {
      throw new ConflictException("no_embedding_model", "No embedding model is set up yet");
    }
    EmbeddingClient.Result result = embeddingClient.embed(settings.embedding(), texts);
    CatalogModel model =
        new CatalogModel(
            settings.embedding().model(),
            "embedding",
            ModelTier.FAST,
            BigDecimal.ZERO,
            BigDecimal.ZERO);
    Usage usage = new Usage(result.tokens(), 0, BigDecimal.ZERO, settings.priceCurrency());
    usageRepository.save(tenantId, new Payer(null, null, null, null), model, usage);
    return new Embeddings(settings.embedding().model(), result.vectors());
  }
}
