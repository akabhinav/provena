package com.provena.tools.call.service;

import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.http.CircuitBreaker;
import com.provena.platform.tenant.TenantSession;
import com.provena.tools.call.client.AppClient;
import com.provena.tools.call.client.AppLookup;
import com.provena.tools.call.client.AppResult;
import com.provena.tools.call.client.OutcomeUnknownException;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.FreshTokens;
import com.provena.tools.connection.repository.ConnectionRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/** Finds the right client for a tool, and stops calling an app that keeps failing. */
@Service
public class AppCallService {

  private static final int FAILURES_TO_PAUSE = 5;
  private static final Duration PAUSE = Duration.ofSeconds(30);

  private final Map<Connection.Kind, AppClient> clients;
  private final ConnectionRepository connectionRepository;
  private final TenantSession tenantSession;
  private final FreshTokens freshTokens;
  private final Map<UUID, CircuitBreaker> breakers = new ConcurrentHashMap<>();

  public AppCallService(
      List<AppClient> clients,
      ConnectionRepository connectionRepository,
      TenantSession tenantSession,
      FreshTokens freshTokens) {
    this.clients = clients.stream().collect(Collectors.toMap(AppClient::kind, client -> client));
    this.connectionRepository = connectionRepository;
    this.tenantSession = tenantSession;
    this.freshTokens = freshTokens;
  }

  /** Call this before saving that a write is on its way. */
  public void requireAvailable(PreparedCall call) {
    if (!breakerOf(call).allowsCalls()) {
      throw new TryAgainLaterException(
          "The app keeps failing, so it is paused for a moment", (int) PAUSE.toSeconds());
    }
    try {
      problemOfSignIn(call.tenantId(), connectionOf(call));
    } catch (RestClientException silent) {
      throw new TryAgainLaterException(
          "The app cannot renew our sign-in right now", (int) PAUSE.toSeconds());
    }
  }

  public AppResult send(PreparedCall call) {
    Connection connection = connectionOf(call);
    Optional<String> problem = problemOfSignIn(call.tenantId(), connection);
    if (problem.isPresent()) {
      return AppResult.refused(problem.get());
    }
    try {
      AppResult result = clients.get(connection.kind()).send(connection, call);
      breakerOf(call).recordSuccess();
      return result;
    } catch (OutcomeUnknownException error) {
      breakerOf(call).recordFailure();
      throw error;
    }
  }

  public AppLookup lookUp(PreparedCall call) {
    Connection connection = connectionOf(call);
    return clients.get(connection.kind()).lookUp(connection, call);
  }

  /** Without a valid sign-in nothing was sent, and the agent must know that for sure. */
  private Optional<String> problemOfSignIn(UUID tenantId, Connection connection) {
    if (connection.login().method() != Connection.Login.Method.SIGN_IN) {
      return Optional.empty();
    }
    try {
      freshTokens.accessToken(tenantId, connection);
      return Optional.empty();
    } catch (ConflictException ended) {
      return Optional.of(ended.getMessage());
    }
  }

  private CircuitBreaker breakerOf(PreparedCall call) {
    return breakers.computeIfAbsent(
        call.tool().connectionId(),
        id -> new CircuitBreaker(FAILURES_TO_PAUSE, PAUSE, Clock.systemUTC()));
  }

  private Connection connectionOf(PreparedCall call) {
    return tenantSession
        .inTransaction(
            call.tenantId(),
            () -> connectionRepository.find(call.tenantId(), call.tool().connectionId()))
        .orElseThrow(() -> new NotFoundException("The connection of " + call.tool().name()));
  }
}
