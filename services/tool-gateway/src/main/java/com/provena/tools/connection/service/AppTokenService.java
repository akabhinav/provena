package com.provena.tools.connection.service;

import com.provena.platform.error.ConflictException;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.SpecJson;
import com.provena.tools.connection.client.SignInClient;
import com.provena.tools.connection.model.AppTokens;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.FreshTokens;
import com.provena.tools.connection.repository.ConnectionRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Keeps the tokens of apps where a person signed in. They are locked, and change by themselves. */
@Service
public class AppTokenService implements FreshTokens {

  private final ConnectionRepository connectionRepository;
  private final TenantSession tenantSession;
  private final SignInClient signInClient;
  private final SecretBox secretBox;

  public AppTokenService(
      ConnectionRepository connectionRepository,
      TenantSession tenantSession,
      SignInClient signInClient,
      SecretBox secretBox) {
    this.connectionRepository = connectionRepository;
    this.tenantSession = tenantSession;
    this.signInClient = signInClient;
    this.secretBox = secretBox;
  }

  @Override
  public String accessToken(UUID tenantId, Connection connection) {
    AppTokens tokens = unlock(tenantId, connection);
    if (!connection.needsSignIn() && tokens.isFresh(Instant.now())) {
      return tokens.accessToken();
    }
    return tenantSession
        .inTransaction(tenantId, () -> renew(tenantId, connection.connectionId()))
        .orElseThrow(() ->
            new ConflictException(
                "sign_in_again",
                "The sign-in to "
                    + connection.name()
                    + " has ended. An admin can sign in again on the Tools page"));
  }

  public byte[] lock(UUID tenantId, AppTokens tokens) {
    return secretBox.lockText(tenantId, SpecJson.write(tokens));
  }

  /**
   * Many apps accept a refresh token only once, and end everything if it comes twice. So the
   * connection is held during this short call, and all others wait for the new token.
   */
  private Optional<String> renew(UUID tenantId, UUID connectionId) {
    Connection held = connectionRepository.findAndHold(tenantId, connectionId).orElse(null);
    if (held == null || held.needsSignIn()) {
      return Optional.empty();
    }
    AppTokens tokens = unlock(tenantId, held);
    if (tokens.isFresh(Instant.now())) {
      return Optional.of(tokens.accessToken());
    }
    Optional<AppTokens> fresh = signInClient.refresh(held.login().place(), tokens);
    byte[] secret = fresh.map(found -> lock(tenantId, found)).orElse(held.lockedSecret());
    connectionRepository.changeLogin(tenantId, held.with(secret, fresh.isEmpty()));
    return fresh.map(AppTokens::accessToken);
  }

  private AppTokens unlock(UUID tenantId, Connection connection) {
    return SpecJson.read(
        secretBox.unlockText(tenantId, connection.lockedSecret()), AppTokens.class);
  }
}
