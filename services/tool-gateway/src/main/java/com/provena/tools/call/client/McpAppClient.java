package com.provena.tools.call.client;

import com.provena.platform.error.ConflictException;
import com.provena.platform.error.InvalidRequestException;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.client.AppLookup.Answer;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Calls business apps through the Model Context Protocol. */
@Component
public class McpAppClient implements AppClient {

  private static final Logger log = LoggerFactory.getLogger(McpAppClient.class);
  private static final Duration LONGEST_CALL = Duration.ofSeconds(20);

  private final CredentialBroker credentialBroker;

  public McpAppClient(CredentialBroker credentialBroker) {
    this.credentialBroker = credentialBroker;
  }

  @Override
  public Connection.Kind kind() {
    return Connection.Kind.MCP;
  }

  public List<Tool> listTools(UUID tenantId, Connection connection) {
    try (McpSyncClient client = open(tenantId, connection)) {
      return client.listTools().tools().stream().map(tool -> toTool(connection, tool)).toList();
    } catch (ConflictException endedSignIn) {
      throw endedSignIn;
    } catch (RuntimeException failure) {
      log.info("The tools of {} could not be read", connection.name(), failure);
      throw new InvalidRequestException(
          "The app did not answer, or it does not accept this key. Check the key and its rights");
    }
  }

  @Override
  public AppResult send(Connection connection, PreparedCall call) {
    try (McpSyncClient client = open(call.tenantId(), connection)) {
      McpSchema.CallToolResult result =
          client.callTool(
              new McpSchema.CallToolRequest(
                  call.tool().route().remoteName(), call.request().arguments()));
      String text = textIn(result);
      if (Boolean.TRUE.equals(result.isError())) {
        return AppResult.refused(text);
      }
      Object data =
          result.structuredContent() == null ? Map.of("text", text) : result.structuredContent();
      return AppResult.done(data);
    } catch (McpError refused) {
      return AppResult.refused(connection.name() + " refused this: " + refused.getMessage());
    } catch (RuntimeException broken) {
      throw new OutcomeUnknownException(connection.name());
    }
  }

  /** The protocol has no way to ask about an earlier call, so a person has to look. */
  @Override
  public AppLookup lookUp(Connection connection, PreparedCall call) {
    return AppLookup.of(Answer.CANNOT_TELL);
  }

  private McpSyncClient open(UUID tenantId, Connection connection) {
    Map<String, String> headers = credentialBroker.headersFor(tenantId, connection);
    URI address = URI.create(connection.address());
    HttpClientStreamableHttpTransport transport =
        HttpClientStreamableHttpTransport.builder(
                address.getScheme() + "://" + address.getAuthority())
            .endpoint(address.getPath().isEmpty() ? "/mcp" : address.getPath())
            .customizeClient(client -> client.followRedirects(HttpClient.Redirect.NEVER))
            .httpRequestCustomizer(
                (request, method, uri, body, context) -> headers.forEach(request::header))
            .build();
    McpSyncClient client = McpClient.sync(transport).requestTimeout(LONGEST_CALL).build();
    client.initialize();
    return client;
  }

  /** A server's own claim that a tool is harmless is not trusted. An admin decides that. */
  private Tool toTool(Connection connection, McpSchema.Tool tool) {
    String words = tool.name().replaceAll("[^A-Za-z0-9]+", "_").toLowerCase(Locale.ROOT);
    Tool.Route route = new Tool.Route(null, null, List.of(), null, null, tool.name());
    return new Tool(
        connection.name() + "." + words,
        connection.connectionId(),
        tool.description() == null ? tool.name() : tool.description(),
        tool.inputSchema(),
        ToolRisk.WRITE,
        true,
        null,
        route);
  }

  private String textIn(McpSchema.CallToolResult result) {
    return result.content().stream()
        .filter(McpSchema.TextContent.class::isInstance)
        .map(content -> ((McpSchema.TextContent) content).text())
        .collect(Collectors.joining("\n"));
  }
}
