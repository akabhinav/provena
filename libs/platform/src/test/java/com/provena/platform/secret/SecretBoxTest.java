package com.provena.platform.secret;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class SecretBoxTest {

  private final SecretBox box = new SecretBox(Base64.getEncoder().encodeToString(new byte[32]));

  @Test
  void aSecretOpensOnlyForItsOwner() {
    byte[] locked = box.lock("tenant-a", "password".getBytes(StandardCharsets.UTF_8));

    assertThat(new String(box.unlock("tenant-a", locked), StandardCharsets.UTF_8))
        .isEqualTo("password");
    assertThatThrownBy(() -> box.unlock("tenant-b", locked))
        .isInstanceOf(IllegalStateException.class);
  }
}
