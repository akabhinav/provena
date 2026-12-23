package com.provena.tools.call.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The secret of a connection goes only to the host that an admin entered. */
class OtherAgentClientTest {

  private static final String KNOWN = "https://partner.example.com/agent";

  @Test
  void anotherPathOnTheSameHostIsFine() {
    assertThat(OtherAgentClient.isSameHost("https://PARTNER.example.com/rpc", KNOWN)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://thief.example.net/rpc",
        "http://partner.example.com/rpc",
        "https://partner.example.com@thief.example.net/rpc",
        "https://partner.example.com:8443/rpc",
        "//partner.example.com/rpc",
        "not an address"
      })
  void everyOtherPlaceIsRefused(String address) {
    assertThat(OtherAgentClient.isSameHost(address, KNOWN)).isFalse();
  }
}
