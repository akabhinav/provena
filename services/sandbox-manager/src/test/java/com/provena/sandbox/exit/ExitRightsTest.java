package com.provena.sandbox.exit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExitRightsTest {

  private final ExitRights rights = new ExitRights();

  @Test
  void aSandboxReachesOnlyItsOwnSitesAndOnlyWhileItRuns() {
    String password = rights.open("one", List.of("example.com"));
    String key =
        "Basic "
            + Base64.getEncoder()
                .encodeToString(("one:" + password).getBytes(StandardCharsets.UTF_8));

    assertThat(rights.mayReach(key, "example.com")).isTrue();
    assertThat(rights.mayReach(key, "shop.example.com")).isTrue();
    assertThat(rights.mayReach(key, "badexample.com")).isFalse();
    assertThat(rights.mayReach(key, "example.com.attacker.net")).isFalse();
    assertThat(rights.mayReach(null, "example.com")).isFalse();
    assertThat(rights.mayReach("Basic !!", "example.com")).isFalse();

    rights.close("one");
    assertThat(rights.mayReach(key, "example.com")).isFalse();
  }
}
