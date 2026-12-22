package com.provena.spec;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ActionFingerprintTest {

  @Test
  void orderAndNumberFormatDoNotMatter() {
    Map<String, Object> first = new LinkedHashMap<>();
    first.put("amount", 8000);
    first.put("order", "A1");
    Map<String, Object> second = new LinkedHashMap<>();
    second.put("order", "A1");
    second.put("amount", new BigDecimal("8000.00"));

    assertThat(ActionFingerprint.of("refunds.create", first))
        .isEqualTo(ActionFingerprint.of("refunds.create", second));
  }

  @Test
  void oneRupeeMoreIsAnotherAction() {
    assertThat(ActionFingerprint.of("refunds.create", Map.of("amount", 8000)))
        .isNotEqualTo(ActionFingerprint.of("refunds.create", Map.of("amount", 8001)));
  }

  @Test
  void textThatLooksLikeANumberIsNotTheNumber() {
    assertThat(ActionFingerprint.of("t", Map.of("a", "1")))
        .isNotEqualTo(ActionFingerprint.of("t", Map.of("a", 1)));
  }
}
