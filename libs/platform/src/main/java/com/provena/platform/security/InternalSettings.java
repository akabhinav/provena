package com.provena.platform.security;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How this service proves who it is to our other services, and which of them may call it. The
 * private key is its own. A service that calls nobody has none.
 */
@ConfigurationProperties("provena.internal")
public record InternalSettings(
    @Nullable String privateKey, @Nullable String publicKeys, @Nullable List<String> callers) {

  public InternalSettings {
    callers = callers == null ? List.of() : List.copyOf(callers);
  }
}
