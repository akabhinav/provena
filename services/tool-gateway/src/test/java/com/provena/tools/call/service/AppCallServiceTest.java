package com.provena.tools.call.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.provena.platform.error.ConflictException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.client.AppClient;
import com.provena.tools.call.client.AppResult;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Connection.Login;
import com.provena.tools.connection.model.FreshTokens;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.repository.ConnectionRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

/** What happens to a call when the sign-in to its app does not work any more. */
class AppCallServiceTest {

  private final AppClient app = mock(AppClient.class);
  private final FreshTokens tokens = mock(FreshTokens.class);
  private final PreparedCall call = mock(PreparedCall.class);
  private AppCallService service;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    UUID id = UUID.randomUUID();
    Login login = new Login(Login.Method.SIGN_IN, null, null, null);
    Connection notes =
        new Connection(id, "notes", Connection.Kind.MCP, "https://notes.test/mcp", login, null);
    ConnectionRepository connections = mock(ConnectionRepository.class);
    when(connections.find(any(), any())).thenReturn(Optional.of(notes));
    TenantSession session = mock(TenantSession.class);
    when(session.inTransaction(any(), any(Supplier.class)))
        .thenAnswer(asked -> asked.<Supplier<?>>getArgument(1).get());
    when(app.kind()).thenReturn(Connection.Kind.MCP);
    when(call.tool())
        .thenReturn(new Tool("notes.add", id, "Adds", null, ToolRisk.WRITE, true, null, null));
    service = new AppCallService(List.of(app), connections, session, tokens);
  }

  @Test
  void withAnEndedSignInNothingIsSentAndTheAgentKnowsIt() {
    when(tokens.accessToken(any(), any()))
        .thenThrow(new ConflictException("sign_in_again", "Sign in again"));

    service.requireAvailable(call);
    AppResult result = service.send(call);

    assertThat(result.isDone()).isFalse();
    verify(app, never()).send(any(), any());
  }

  @Test
  void ifTheSignInServerIsSilentTheCallWaitsBeforeAnythingIsSent() {
    when(tokens.accessToken(any(), any())).thenThrow(new ResourceAccessException("silent"));

    assertThatThrownBy(() -> service.requireAvailable(call))
        .isInstanceOf(TryAgainLaterException.class);
  }
}
