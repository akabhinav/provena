package com.provena.platform.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where sign-in tokens come from, and the secret that services share. */
@ConfigurationProperties("provena.auth")
public record AuthSettings(
    String issuer, String jwksUri, String audience, String internalSecret, String serviceName) {

  private static final int SHORTEST_SECRET = 32;

  public AuthSettings {
    if (audience == null || audience.isBlank()) {
      throw new IllegalArgumentException("Set the audience that sign-in tokens must name");
    }
    if (internalSecret == null || internalSecret.length() < SHORTEST_SECRET) {
      throw new IllegalArgumentException("INTERNAL_SECRET needs at least 32 characters");
    }
  }
}
