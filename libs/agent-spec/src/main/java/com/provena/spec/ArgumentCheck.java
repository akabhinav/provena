package com.provena.spec;

import com.networknt.schema.SchemaException;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Checks the values of a tool call against that tool's input schema. */
public final class ArgumentCheck {

  private static final SchemaRegistry REGISTRY =
      SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

  /** More digits than any amount or ID needs. */
  private static final int MOST_DIGITS = 100;

  private ArgumentCheck() {}

  public static List<String> problemsIn(Map<String, Object> arguments, Map<String, Object> schema) {
    if (hasTooLongNumber(arguments)) {
      return List.of("A number has more than " + MOST_DIGITS + " digits");
    }
    JsonNode schemaNode = SpecJson.MAPPER.valueToTree(schema);
    JsonNode argumentsNode =
        SpecJson.MAPPER.readTree(SpecJson.MAPPER.writeValueAsString(arguments));
    try {
      return REGISTRY.getSchema(schemaNode).validate(argumentsNode).stream()
          .map(error -> (error.getInstanceLocation() + " " + error.getMessage()).strip())
          .toList();
    } catch (SchemaException unreadable) {
      // Such as a schema that points to a web address. We never open an address for a schema.
      return List.of("The description of this tool's values cannot be used");
    }
  }

  /** Few letters can stand for a number with a billion digits, such as 1e999999999. */
  public static boolean isTooLong(BigDecimal number) {
    return Math.abs((long) number.scale()) > MOST_DIGITS || number.precision() > MOST_DIGITS;
  }

  private static boolean hasTooLongNumber(Object value) {
    return switch (value) {
      case Map<?, ?> map -> map.values().stream().anyMatch(ArgumentCheck::hasTooLongNumber);
      case Collection<?> list -> list.stream().anyMatch(ArgumentCheck::hasTooLongNumber);
      case Number number -> isTooLong(new BigDecimal(number.toString()));
      case null, default -> false;
    };
  }
}
