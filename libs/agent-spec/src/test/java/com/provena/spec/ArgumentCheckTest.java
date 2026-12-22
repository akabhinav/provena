package com.provena.spec;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ArgumentCheckTest {

  private static final Map<String, Object> ANYTHING = Map.of("type", "object");

  @Test
  void aNumberThatWouldFillTheMemoryIsRefused() {
    Map<String, Object> hidden =
        Map.of("lines", List.of(Map.of("amount", new BigDecimal("1e999999999"))));

    assertThat(ArgumentCheck.problemsIn(hidden, ANYTHING)).isNotEmpty();
    assertThat(ArgumentCheck.problemsIn(Map.of("amount", 12_000.50), ANYTHING)).isEmpty();
    assertThat(ActionFingerprint.of("pay", hidden)).hasSize(64);
  }

  @Test
  void aSchemaCannotMakeUsOpenAnAddress() throws Exception {
    AtomicInteger visits = new AtomicInteger();
    HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          visits.incrementAndGet();
          exchange.sendResponseHeaders(200, 2);
          exchange.getResponseBody().write("{}".getBytes());
          exchange.close();
        });
    server.start();
    try {
      String address = "http://localhost:" + server.getAddress().getPort() + "/schema";
      Map<String, Object> schema = Map.of("properties", Map.of("a", Map.of("$ref", address)));

      assertThat(ArgumentCheck.problemsIn(Map.of("a", 1), schema)).isNotEmpty();
      assertThat(visits.get()).isZero();
    } finally {
      server.stop(0);
    }
  }
}
