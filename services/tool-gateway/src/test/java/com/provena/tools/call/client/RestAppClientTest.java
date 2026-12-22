package com.provena.tools.call.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.provena.contract.tool.RunContext;
import com.provena.contract.tool.ToolCallRequest;
import com.provena.platform.http.OutsideHttp;
import com.provena.platform.security.Caller;
import com.provena.spec.Autonomy;
import com.provena.spec.RunMode;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Connection.Login;
import com.provena.tools.connection.model.Tool;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/** Sends real requests to a small server that remembers what it was asked. */
class RestAppClientTest {

  private final List<String> visited = new CopyOnWriteArrayList<>();
  private final CredentialBroker credentials = mock(CredentialBroker.class);
  private HttpServer app;
  private RestAppClient client;
  private Connection connection;

  @BeforeEach
  void setUp() throws Exception {
    app = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    app.createContext(
        "/",
        exchange -> {
          visited.add(exchange.getRequestURI().getRawPath());
          exchange.getResponseHeaders().add("Location", "/secret");
          exchange.sendResponseHeaders(visited.getLast().endsWith("/moved") ? 302 : 204, -1);
          exchange.close();
        });
    app.start();
    String address = "http://localhost:" + app.getAddress().getPort() + "/api";
    Login login = new Login(Login.Method.NONE, null, null, null);
    connection =
        new Connection(UUID.randomUUID(), "app", Connection.Kind.REST, address, login, null);
    when(credentials.headersFor(any(), any())).thenReturn(Map.of());
    client = new RestAppClient(credentials, new OutsideHttp(RestClient.builder()));
  }

  @AfterEach
  void tearDown() {
    app.stop(0);
  }

  @Test
  void aValueCannotClimbOutOfItsPath() {
    for (String value : List.of("..", ".", "../admin", "x/../../admin", "..\\admin")) {
      assertThat(client.send(connection, read(value)).isDone()).as(value).isFalse();
    }
    assertThat(visited).isEmpty();
  }

  @Test
  void aNormalValueStaysOnePartOfThePath() {
    client.send(connection, read("INV 10/01..a"));

    assertThat(visited).containsExactly("/api/bills/INV%2010%2F01..a");
  }

  @Test
  void aRedirectIsNotFollowed() {
    client.send(connection, read("moved"));

    assertThat(visited).containsExactly("/api/bills/moved");
  }

  private PreparedCall read(String bill) {
    Tool.Route route = new Tool.Route("GET", "/bills/{bill}", List.of(), null, null, null);
    Tool tool =
        new Tool(
            "app.bill",
            connection.connectionId(),
            "Reads",
            Map.of(),
            ToolRisk.READ,
            false,
            null,
            route);
    RunContext run =
        new RunContext(UUID.randomUUID(), UUID.randomUUID(), 1, RunMode.LIVE, false, null, null);
    return new PreparedCall(
        new Caller(UUID.randomUUID(), "user", "User", Set.of()),
        new ToolCallRequest("c", "app.bill", Map.of("bill", bill), run, false, null, null),
        tool,
        new ToolGrant("app.bill", Autonomy.ACT, null, null, List.of()),
        RunMode.LIVE,
        null);
  }
}
