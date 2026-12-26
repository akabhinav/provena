package com.provena.models.completion.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.Payer;
import com.provena.models.completion.client.ProviderClient;
import com.provena.models.completion.client.ProviderException;
import com.provena.models.completion.model.AnswerListener;
import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelRoute;
import com.provena.platform.error.InvalidRequestException;
import com.provena.spec.ModelTier;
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

  private static final CompletionRequest TINY =
      new CompletionRequest(
          new Payer(null, null, null, null),
          CompletionRequest.Purpose.STUDIO,
          ModelTier.FAST,
          null,
          List.of(new ChatMessage(ChatMessage.Role.USER, "Say yes.", List.of(), null)),
          List.of(),
          null,
          50,
          "USD",
          0);

  private final Map<String, ProviderClient> clients;
  private final ProviderHealth health;

  public AskProviderService(List<ProviderClient> clients, ProviderHealth health) {
    this.clients =
        clients.stream().collect(Collectors.toMap(ProviderClient::kind, client -> client));
    this.health = health;
  }

  public boolean isHealthy(ModelRoute route) {
    return health.of(route.line()).allowsCalls();
  }

  /** Returns nothing if this provider failed and another one should be tried. */
  public Optional<ModelAnswer> ask(
      ModelRoute route, CompletionRequest request, AnswerListener listener) {
    try {
      ModelAnswer answer = send(route, request, listener);
      health.of(route.line()).recordSuccess();
      return Optional.of(answer);
    } catch (ProviderException error) {
      log.warn("Model {} failed: {}", route.model().id(), error.getMessage());
      if (error.kind() == ProviderException.Kind.OUR_MISTAKE) {
        throw new InvalidRequestException("The model refused this request as invalid");
      }
      health.of(route.line()).recordFailure();
      listener.onStartAgain();
      return Optional.empty();
    }
  }

  /** Asks one tiny question. Says in plain words what went wrong, or nothing if all is well. */
  public Optional<String> problemWith(ModelRoute route) {
    try {
      send(route, TINY, AnswerListener.NOBODY);
      return Optional.empty();
    } catch (ProviderException error) {
      return Optional.of(error.getMessage());
    }
  }

  private ModelAnswer send(ModelRoute route, CompletionRequest request, AnswerListener listener) {
    return clients
        .get(route.provider().kind())
        .ask(route.provider(), route.model().id(), request, listener);
  }
}
