package com.provena.runtime.run.rules;

import com.provena.contract.completion.ToolOffer;
import com.provena.contract.completion.ToolRequest;
import com.provena.spec.AgentSpec;
import com.provena.spec.ArgumentCheck;
import com.provena.spec.FixedStep.FieldType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Lets a model fill in named values, so that later steps can decide with them. */
public final class NamedFields {

  public static final String GIVE = "give_fields";

  private NamedFields() {}

  public static ToolOffer offer(Map<String, FieldType> fields) {
    return new ToolOffer(GIVE, "Gives your result. Fill in every field.", schemaOf(fields));
  }

  /** Returns the values, or nothing if one is missing or has the wrong kind. */
  public static Optional<Map<String, Object>> read(
      AgentSpec spec, List<ToolRequest> requests, Map<String, FieldType> fields) {
    return requests.stream()
        .filter(request -> GIVE.equals(request.name()))
        .map(ToolRequest::arguments)
        .filter(values -> ArgumentCheck.problemsIn(values, schemaOf(fields)).isEmpty())
        .findFirst()
        .map(values -> clean(spec, values));
  }

  /** The same rule for personal data as in a written answer. */
  private static Map<String, Object> clean(AgentSpec spec, Map<String, Object> values) {
    Map<String, Object> cleaned = new LinkedHashMap<>();
    values.forEach((name, value) -> cleaned.put(name, cleanOne(spec, value)));
    return cleaned;
  }

  private static Object cleanOne(AgentSpec spec, Object value) {
    return switch (value) {
      case String text -> OutputRules.clean(spec, text);
      case List<?> list -> list.stream().map(item -> cleanOne(spec, item)).toList();
      default -> value;
    };
  }

  private static Map<String, Object> schemaOf(Map<String, FieldType> fields) {
    Map<String, Object> properties = new TreeMap<>();
    fields.forEach((name, type) -> properties.put(name, typeOf(type)));
    return Map.of(
        "type",
        "object",
        "properties",
        properties,
        "required",
        List.copyOf(properties.keySet()),
        "additionalProperties",
        false);
  }

  private static Map<String, Object> typeOf(FieldType type) {
    return switch (type) {
      case TEXT -> Map.of("type", "string");
      case NUMBER -> Map.of("type", "number");
      case YES_NO -> Map.of("type", "boolean");
      case LIST -> Map.of("type", "array", "items", Map.of("type", "string"));
    };
  }
}
