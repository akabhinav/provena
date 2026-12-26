package com.provena.models.completion.service;

import com.provena.contract.completion.CompletionRequest;
import com.provena.models.completion.model.ModelRoute;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.repository.UsageRepository;
import com.provena.models.completion.rules.ModelRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Finds the ways to a model for a question. A company with its own keys gets its own models first.
 * New work uses only those. Versions that were tested earlier with a model of Provena keep running
 * on it until the next version is published, so a new key never stops a live agent.
 */
@Service
public class ModelRouteService {

  private final ModelSettings settings;
  private final OwnKeyService ownKeyService;
  private final AskProviderService askProviderService;
  private final UsageRepository usageRepository;

  public ModelRouteService(
      ModelSettings settings,
      OwnKeyService ownKeyService,
      AskProviderService askProviderService,
      UsageRepository usageRepository) {
    this.settings = settings;
    this.ownKeyService = ownKeyService;
    this.askProviderService = askProviderService;
    this.usageRepository = usageRepository;
  }

  public List<ModelRoute> healthyRoutes(UUID tenantId, CompletionRequest request) {
    boolean isLive = request.purpose() == CompletionRequest.Purpose.LIVE;
    Set<String> tested =
        isLive ? usageRepository.findTestedModels(tenantId, request.payer()) : Set.of();
    List<ModelRoute> own = ownKeyService.routesOf(tenantId);
    List<ModelRoute> routes = new ArrayList<>(ModelRules.candidates(request, own, tested));
    if (isLive || own.isEmpty()) {
      routes.addAll(ModelRules.candidates(request, ourRoutes(isLive), tested));
    }
    return routes.stream().filter(askProviderService::isHealthy).toList();
  }

  private List<ModelRoute> ourRoutes(boolean isLive) {
    List<CatalogModel> models = isLive ? settings.usableModels() : settings.modelsForNewWork();
    return models.stream()
        .map(model ->
            new ModelRoute(
                model, settings.providers().get(model.provider()), model.provider(), false))
        .toList();
  }
}
