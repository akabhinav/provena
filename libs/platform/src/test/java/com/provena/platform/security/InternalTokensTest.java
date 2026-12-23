package com.provena.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.spec.RunMode;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

class InternalTokensTest {

  private static final Caller CALLER = Caller.service(UUID.randomUUID(), "agent-runtime");
  private static final SandboxRun RUN =
      new SandboxRun(
          UUID.randomUUID(),
          UUID.randomUUID(),
          1,
          RunMode.LIVE,
          1000,
          BigDecimal.TEN,
          "INR",
          null,
          null);

  private final TestKeys keys = new TestKeys();
  private final InternalTokens toolGateway =
      keys.tokensOf("tool-gateway", "agent-runtime", "studio-api");

  @Test
  void aTokenWorksOnlyAtTheServiceItWasMadeFor() {
    String token = keys.tokensOf("agent-runtime").issue("tool-gateway", CALLER);

    assertThat(toolGateway.read(token).getSubject()).isEqualTo(CALLER.userId());
    InternalTokens modelGateway = keys.tokensOf("model-gateway", "agent-runtime");
    assertThatThrownBy(() -> modelGateway.read(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void aServiceThatIsNotOnTheListOfCallersIsRefused() {
    String token = keys.tokensOf("sandbox-manager").issue("tool-gateway", CALLER);

    assertThatThrownBy(() -> toolGateway.read(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void aServiceCannotUseTheNameOfAnotherService() {
    String token = keys.pretender("sandbox-manager", "agent-runtime").issue("tool-gateway", CALLER);

    assertThatThrownBy(() -> toolGateway.read(token)).isInstanceOf(JwtException.class);
  }

  @Test
  void onlyTheRuntimeCanGiveATokenToASandbox() {
    Duration lifetime = Duration.ofMinutes(5);
    String real = keys.tokensOf("agent-runtime").issueForSandbox(CALLER, RUN, lifetime);
    String other = keys.tokensOf("studio-api").issueForSandbox(CALLER, RUN, lifetime);

    assertThat(toolGateway.read(real).getClaimAsString("scope")).isEqualTo("sandbox");
    assertThatThrownBy(() -> toolGateway.read(other)).isInstanceOf(JwtException.class);
  }

  @Test
  void aServiceWithoutAKeyOrWithoutTheKeyOfACallerSaysSo() {
    assertThatThrownBy(() -> toolGateway.issue("agent-runtime", CALLER))
        .hasMessageContaining("has no key");
    assertThatThrownBy(() -> keys.tokensOf("studio-api", "knowledge"))
        .hasMessageContaining("no key of knowledge");
  }

  @Test
  void bothKeysWorkWhileTheKeyOfAServiceIsBeingChanged() {
    TestKeys before = new TestKeys();
    AuthSettings auth = new AuthSettings("http://issuer", "http://certs", "provena", "tools");
    InternalSettings both =
        new InternalSettings(
            "", before.publicKeys() + "," + keys.publicKeys(), List.of("agent-runtime"));
    InternalTokens tools = new InternalTokens(auth, both);

    for (TestKeys time : List.of(before, keys)) {
      String token = time.tokensOf("agent-runtime").issue("tools", CALLER);
      assertThat(tools.read(token).getSubject()).isEqualTo(CALLER.userId());
    }
  }
}
