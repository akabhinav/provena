package com.provena.studio.pipeline.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.studio.pipeline.model.KeyParts;
import java.security.SecureRandom;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KeyRulesTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID KEY = UUID.randomUUID();

  @Test
  void aKeyNamesItsCompanyAndItself() {
    String key = KeyRules.write(TENANT, KEY, new SecureRandom());
    KeyParts parts = KeyRules.read("Bearer " + key).orElseThrow();
    assertThat(parts.tenantId()).isEqualTo(TENANT);
    assertThat(parts.keyId()).isEqualTo(KEY);
    assertThat(parts.hash()).isEqualTo(KeyRules.read(key).orElseThrow().hash());
  }

  @Test
  void theSameIdsWithAnotherSecretGiveAnotherHash() {
    byte[] first =
        KeyRules.read(KeyRules.write(TENANT, KEY, new SecureRandom())).orElseThrow().hash();
    byte[] other =
        KeyRules.read(KeyRules.write(TENANT, KEY, new SecureRandom())).orElseThrow().hash();
    assertThat(first).isNotEqualTo(other);
  }

  @Test
  void anythingElseIsNoKey() {
    assertThat(KeyRules.read(null)).isEmpty();
    assertThat(KeyRules.read("Bearer eyJhbGciOi")).isEmpty();
    assertThat(KeyRules.read("pvk_not base64")).isEmpty();
    assertThat(KeyRules.read("pvk_c2hvcnQ")).isEmpty();
  }
}
