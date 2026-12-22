package com.provena.sandbox.exit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ProxyRequestTest {

  @Test
  void aRequestCannotNameAnotherSiteThanTheCheckedOne() throws IOException {
    ProxyRequest request =
        read("GET http://example.com/a?b=1 HTTP/1.1\r\nHost: secret.example\r\nAccept: x\r\n\r\n");

    String head = new String(request.headForSite(), StandardCharsets.US_ASCII);

    assertThat(head)
        .startsWith("GET /a?b=1 HTTP/1.1\r\nHost: example.com\r\n")
        .contains("Accept: x\r\n")
        .doesNotContain("secret.example");
  }

  @Test
  void onlyThePortsOfWebsitesAreWebPorts() throws IOException {
    assertThat(read("CONNECT example.com:443 HTTP/1.1\r\n\r\n").isWebPort()).isTrue();
    assertThat(read("CONNECT example.com:25 HTTP/1.1\r\n\r\n").isWebPort()).isFalse();
  }

  private static ProxyRequest read(String text) throws IOException {
    return ProxyRequest.read(
        new ByteArrayInputStream(text.getBytes(StandardCharsets.US_ASCII)), 10_000);
  }
}
