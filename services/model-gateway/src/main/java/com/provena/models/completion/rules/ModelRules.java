package com.provena.models.completion.rules;

import com.provena.contract.completion.CompletionRequest;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.spec.ModelTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Decides which models may answer, and in which order to try them. */
public final class ModelRules {

  private ModelRules() {}

  public static List<CatalogModel> candidates(
      CompletionRequest request, List<CatalogModel> usable, Set<String> testedModels) {
    List<CatalogModel> ordered = new ArrayList<>(ofTier(usable, request.tier()));
    if (request.fallbackTier() != null) {
      ofTier(usable, request.fallbackTier()).stream()
          .filter(model -> !ordered.contains(model))
          .forEach(ordered::add);
    }
    return switch (request.purpose()) {
      case STUDIO -> ordered;
      case TEST -> rehearseOne(ordered, request.rehearsal());
      case LIVE -> ordered.stream().filter(model -> testedModels.contains(model.id())).toList();
    };
  }

  /**
   * Repeated test runs take turns, so the fallback has passed the same tests before it is needed.
   */
  private static List<CatalogModel> rehearseOne(List<CatalogModel> ordered, int rehearsal) {
    return ordered.isEmpty() ? ordered : List.of(ordered.get(rehearsal % ordered.size()));
  }

  private static List<CatalogModel> ofTier(List<CatalogModel> models, ModelTier tier) {
    return models.stream().filter(model -> model.tier() == tier).toList();
  }
}
