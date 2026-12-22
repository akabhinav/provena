package com.provena.platform.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where the sign-in tokens of people come from, and the name of this service. */
@ConfigurationProperties("provena.auth")
public record AuthSettings(String issuer, String jwksUri, String audience, String serviceName) {

  public AuthSettings {
    if (audience == null || audience.isBlank()) {
      throw new IllegalArgumentException("Set the audience that sign-in tokens must name");
    }
  }
}
