package com.provena.spec;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Checks the values of a tool call against that tool's input schema. */
public final class ArgumentCheck {

  private static final SchemaRegistry REGISTRY =
      SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

  private ArgumentCheck() {}

  public static List<String> problemsIn(Map<String, Object> arguments, Map<String, Object> schema) {
    JsonNode schemaNode = SpecJson.MAPPER.valueToTree(schema);
    JsonNode argumentsNode =
        SpecJson.MAPPER.readTree(SpecJson.MAPPER.writeValueAsString(arguments));
    return REGISTRY.getSchema(schemaNode).validate(argumentsNode).stream()
        .map(error -> (error.getInstanceLocation() + " " + error.getMessage()).strip())
        .toList();
  }
}
