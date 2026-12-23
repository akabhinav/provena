package com.provena.tools.connection.service;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.SpecJson;
import com.provena.spec.ToolDescription;
import com.provena.tools.call.client.McpAppClient;
import com.provena.tools.call.client.OtherAgentClient;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.ImportRequest;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.repository.ConnectionRepository;
import com.provena.tools.connection.repository.ToolRepository;
import com.provena.tools.connection.rules.OpenApiRules;
import com.provena.tools.connection.rules.SandboxTools;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import tools.jackson.databind.JsonNode;

/** Finds the tools of a connected app and saves them. */
@Service
public class ImportToolsService {

  private final ConnectionRepository connectionRepository;
  private final ToolRepository toolRepository;
  private final TenantSession tenantSession;
  private final McpAppClient mcpAppClient;
  private final OtherAgentClient otherAgentClient;

  public ImportToolsService(
      ConnectionRepository connectionRepository,
      ToolRepository toolRepository,
      TenantSession tenantSession,
      McpAppClient mcpAppClient,
      OtherAgentClient otherAgentClient) {
    this.connectionRepository = connectionRepository;
    this.toolRepository = toolRepository;
    this.tenantSession = tenantSession;
    this.mcpAppClient = mcpAppClient;
    this.otherAgentClient = otherAgentClient;
  }

  public List<ToolDescription> importTools(
      Caller caller, UUID connectionId, ImportRequest request) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    Connection connection =
        tenantSession
            .inTransaction(tenantId, () -> connectionRepository.find(tenantId, connectionId))
            .orElseThrow(() -> new NotFoundException("The connection"));
    List<Tool> tools = findTools(tenantId, connection, request);
    tenantSession.inTransaction(
        tenantId, () -> tools.forEach(tool -> toolRepository.save(tenantId, tool)));
    return tools.stream().map(Tool::describe).toList();
  }

  private List<Tool> findTools(UUID tenantId, Connection connection, ImportRequest request) {
    return switch (connection.kind()) {
      case REST -> OpenApiRules.toolsIn(readFile(request.openApi()), connection);
      case MCP -> mcpAppClient.listTools(tenantId, connection);
      case A2A -> otherAgentClient.listTools(tenantId, connection);
      case SANDBOX -> SandboxTools.forConnection(connection.connectionId());
    };
  }

  /** OpenAPI files come as JSON or YAML. JSON is also valid YAML, so one reader is enough. */
  private JsonNode readFile(@Nullable String openApi) {
    if (openApi == null || openApi.isBlank()) {
      throw new InvalidRequestException("Paste the OpenAPI file of this app");
    }
    try {
      Object content = new Yaml(new SafeConstructor(new LoaderOptions())).load(openApi);
      return SpecJson.MAPPER.valueToTree(content);
    } catch (YAMLException broken) {
      throw new InvalidRequestException("This is not a valid OpenAPI file");
    }
  }
}
