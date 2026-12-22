package com.provena.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

class InternalTokensTest {

  private static final String SECRET = "a-shared-secret-with-enough-characters";
  private static final Caller CALLER = Caller.service(UUID.randomUUID(), "agent-runtime");

  @Test
  void aTokenWorksOnlyAtTheServiceItWasMadeFor() {
    String token = tokensAt("agent-runtime").issue("tool-gateway", CALLER);

    assertThat(tokensAt("tool-gateway").read(token).getSubject()).isEqualTo(CALLER.userId());
    assertThatThrownBy(() -> tokensAt("model-gateway").read(token))
        .isInstanceOf(JwtException.class);
  }

  private InternalTokens tokensAt(String service) {
    return new InternalTokens(
        new AuthSettings("issuer", "http://keys", "provena", SECRET, service));
  }
}
