package com.provena.models.completion.service;

import com.provena.contract.completion.CompletionRequest;
import com.provena.models.completion.client.ProviderClient;
import com.provena.models.completion.client.ProviderException;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import com.provena.models.completion.model.ModelSettings.ProviderSettings;
import com.provena.platform.error.InvalidRequestException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Sends a question to one provider and remembers whether it was healthy. */
@Service
public class AskProviderService {

  private static final Logger log = LoggerFactory.getLogger(AskProviderService.class);

  private final Map<String, ProviderClient> clients;
  private final ProviderHealth health;
  private final ModelSettings settings;

  public AskProviderService(
      List<ProviderClient> clients, ProviderHealth health, ModelSettings settings) {
    this.clients =
        clients.stream().collect(Collectors.toMap(ProviderClient::kind, client -> client));
    this.health = health;
    this.settings = settings;
  }

  public boolean isHealthy(CatalogModel model) {
    return health.of(model.provider()).allowsCalls();
  }

  /** Returns nothing if this provider failed and another one should be tried. */
  public Optional<ModelAnswer> ask(
      CatalogModel model, CompletionRequest request, AnswerListener listener) {
    ProviderSettings provider = settings.providers().get(model.provider());
    try {
      ModelAnswer answer =
          clients.get(provider.kind()).ask(provider, model.id(), request, listener);
      health.of(model.provider()).recordSuccess();
      return Optional.of(answer);
    } catch (ProviderException error) {
      log.warn("Model {} failed: {}", model.id(), error.getMessage());
      if (error.kind() == ProviderException.Kind.OUR_MISTAKE) {
        throw new InvalidRequestException("The model refused this request as invalid");
      }
      health.of(model.provider()).recordFailure();
      listener.onStartAgain();
      return Optional.empty();
    }
  }
}
