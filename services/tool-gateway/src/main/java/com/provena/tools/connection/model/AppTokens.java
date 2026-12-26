package com.provena.tools.connection.model;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * What an app gave us after a person signed in. It is locked in the database. Without "expiresAt"
 * the token works until somebody takes it back.
 */
public record AppTokens(
    @Nullable String clientSecret,
    String accessToken,
    @Nullable String refreshToken,
    @Nullable Instant expiresAt) {

  private static final Duration EARLY = Duration.ofMinutes(1);

  public boolean isFresh(Instant now) {
    return expiresAt == null || expiresAt.isAfter(now.plus(EARLY));
  }
}
