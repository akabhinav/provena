package com.provena.models.completion.rules;

import com.provena.contract.completion.CompletionRequest;
import com.provena.models.completion.model.ModelRoute;
import com.provena.spec.ModelTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Decides which models may answer, and in which order to try them. */
public final class ModelRules {

  private ModelRules() {}

  public static List<ModelRoute> candidates(
      CompletionRequest request, List<ModelRoute> usable, Set<String> testedModels) {
    List<ModelRoute> ordered = new ArrayList<>(ofTier(usable, request.tier()));
    if (request.fallbackTier() != null) {
      ofTier(usable, request.fallbackTier()).stream()
          .filter(route -> !ordered.contains(route))
          .forEach(ordered::add);
    }
    return switch (request.purpose()) {
      case STUDIO -> ordered;
      case TEST -> rehearseOne(ordered, request.rehearsal());
      case LIVE ->
          ordered.stream().filter(route -> testedModels.contains(route.model().id())).toList();
    };
  }

  /**
   * Repeated test runs take turns, so the fallback has passed the same tests before it is needed.
   */
  private static List<ModelRoute> rehearseOne(List<ModelRoute> ordered, int rehearsal) {
    return ordered.isEmpty() ? ordered : List.of(ordered.get(rehearsal % ordered.size()));
  }

  private static List<ModelRoute> ofTier(List<ModelRoute> models, ModelTier tier) {
    return models.stream().filter(route -> route.model().tier() == tier).toList();
  }
}
