package com.provena.tools.connection.rules;

import com.provena.spec.SpecJson;
import com.provena.spec.ToolRisk;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Tool;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Reads tools from an OpenAPI file. */
public final class OpenApiRules {

  private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete");
  private static final Set<String> REPEAT_HEADERS = Set.of("idempotency-key", "x-idempotency-key");
  private static final int DEEPEST_REFERENCE = 8;

  private final JsonNode api;
  private final Connection connection;

  private OpenApiRules(JsonNode api, Connection connection) {
    this.api = api;
    this.connection = connection;
  }

  public static List<Tool> toolsIn(JsonNode api, Connection connection) {
    return new OpenApiRules(api, connection).readAll();
  }

  private List<Tool> readAll() {
    List<Tool> tools = new ArrayList<>();
    for (Map.Entry<String, JsonNode> path : api.path("paths").properties()) {
      path.getValue().properties().stream()
          .filter(operation -> METHODS.contains(operation.getKey()))
          .map(operation -> toTool(path.getKey(), operation.getKey(), operation.getValue()))
          .forEach(tools::add);
    }
    return tools;
  }

  private Tool toTool(String path, String method, JsonNode operation) {
    Fields fields = new Fields();
    operation.path("parameters").forEach(parameter -> addParameter(resolve(parameter, 0), fields));
    addBody(resolve(operation.path("requestBody"), 0), fields);
    boolean isRead = "get".equals(method);
    Map<String, Object> schema =
        Map.of(
            "type",
            "object",
            "properties",
            fields.properties,
            "required",
            fields.required,
            "additionalProperties",
            false);
    return new Tool(
        nameOf(operation, method, path),
        connection.connectionId(),
        descriptionOf(operation, method, path),
        schema,
        isRead ? ToolRisk.READ : ToolRisk.WRITE,
        true,
        null,
        routeOf(path, method, operation, fields));
  }

  private Tool.Route routeOf(String path, String method, JsonNode operation, Fields fields) {
    return new Tool.Route(
        method.toUpperCase(Locale.ROOT),
        path,
        fields.queryFields,
        fields.repeatKeyHeader,
        operation.path("x-provena-look-up").asString(null),
        null);
  }

  private String nameOf(JsonNode operation, String method, String path) {
    String id = operation.path("operationId").asString(method + "_" + path);
    if (id.matches("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+")) {
      return id;
    }
    String words =
        id.replaceAll("([a-z0-9])([A-Z])", "$1_$2")
            .replaceAll("[^A-Za-z0-9]+", "_")
            .replaceAll("^_|_$", "")
            .toLowerCase(Locale.ROOT);
    return connection.name() + "." + words;
  }

  private String descriptionOf(JsonNode operation, String method, String path) {
    String summary = operation.path("description").asString(operation.path("summary").asString(""));
    return summary.isBlank() ? method.toUpperCase(Locale.ROOT) + " " + path : summary;
  }

  private void addParameter(JsonNode parameter, Fields fields) {
    String name = parameter.path("name").asString();
    String place = parameter.path("in").asString();
    if ("header".equals(place)) {
      fields.noticeHeader(name);
      return;
    }
    fields.add(name, valuesOf(parameter.path("schema")), parameter.path("required").asBoolean());
    if ("query".equals(place)) {
      fields.queryFields.add(name);
    }
  }

  private void addBody(JsonNode body, Fields fields) {
    JsonNode schema = resolve(body.at("/content/application~1json/schema"), 0);
    Set<String> required = new HashSet<>();
    schema.path("required").forEach(name -> required.add(name.asString()));
    schema
        .path("properties")
        .properties()
        .forEach(field ->
            fields.add(
                field.getKey(), valuesOf(field.getValue()), required.contains(field.getKey())));
  }

  private Map<String, Object> valuesOf(JsonNode schema) {
    return SpecJson.readValues(resolve(schema, 0).toString());
  }

  /** Copies references into place, because a model cannot follow them. */
  private JsonNode resolve(JsonNode node, int depth) {
    if (depth > DEEPEST_REFERENCE) {
      return SpecJson.MAPPER.createObjectNode();
    }
    if (node.has("$ref")) {
      String pointer = node.path("$ref").asString().replaceFirst("^#", "");
      return resolve(api.at(pointer), depth + 1);
    }
    if (node instanceof ObjectNode object) {
      ObjectNode copy = SpecJson.MAPPER.createObjectNode();
      object
          .properties()
          .forEach(field -> copy.set(field.getKey(), resolve(field.getValue(), depth + 1)));
      return copy;
    }
    if (node instanceof ArrayNode list) {
      ArrayNode copy = SpecJson.MAPPER.createArrayNode();
      list.forEach(item -> copy.add(resolve(item, depth + 1)));
      return copy;
    }
    return node;
  }

  private static final class Fields {
    private final Map<String, Object> properties = new LinkedHashMap<>();
    private final List<String> required = new ArrayList<>();
    private final List<String> queryFields = new ArrayList<>();
    private String repeatKeyHeader;

    private void add(String name, Map<String, Object> schema, boolean isRequired) {
      properties.put(name, schema);
      if (isRequired) {
        required.add(name);
      }
    }

    private void noticeHeader(String name) {
      if (REPEAT_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
        repeatKeyHeader = name;
      }
    }
  }
}
