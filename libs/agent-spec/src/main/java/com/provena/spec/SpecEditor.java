package com.provena.spec;

import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Applies proposed edits to a copy of a spec. The original never changes. */
public final class SpecEditor {

  private SpecEditor() {}

  public static JsonNode apply(JsonNode spec, List<SpecChange> changes) {
    JsonNode edited = spec.deepCopy();
    changes.forEach(change -> applyOne(edited, change));
    return edited;
  }

  private static void applyOne(JsonNode spec, SpecChange change) {
    JsonNode value = SpecJson.MAPPER.valueToTree(change.value());
    switch (change.kind()) {
      case ADD -> listAt(spec, change.path()).add(value);
      case SET -> setAt(spec, change.path(), value);
      case REMOVE -> removeAt(spec, change.path());
    }
  }

  private static ArrayNode listAt(JsonNode spec, String path) {
    if (spec.at(path).isMissingNode()) {
      setAt(spec, path, SpecJson.MAPPER.createArrayNode());
    }
    if (spec.at(path) instanceof ArrayNode list) {
      return list;
    }
    throw new InvalidSpecChangeException(path + " is not a list");
  }

  private static void setAt(JsonNode spec, String path, JsonNode value) {
    String name = lastPart(path);
    JsonNode parent = parentOf(spec, path);
    if (parent instanceof ObjectNode object) {
      object.set(name, value);
    } else if (parent instanceof ArrayNode list && isIndexIn(list, name)) {
      list.set(Integer.parseInt(name), value);
    } else {
      throw new InvalidSpecChangeException(path + " does not exist");
    }
  }

  private static void removeAt(JsonNode spec, String path) {
    String name = lastPart(path);
    JsonNode parent = parentOf(spec, path);
    if (parent instanceof ObjectNode object) {
      object.remove(name);
    } else if (parent instanceof ArrayNode list && isIndexIn(list, name)) {
      list.remove(Integer.parseInt(name));
    } else {
      throw new InvalidSpecChangeException(path + " does not exist");
    }
  }

  private static JsonNode parentOf(JsonNode spec, String path) {
    if (!path.startsWith("/")) {
      throw new InvalidSpecChangeException("A path starts with /, but this one is " + path);
    }
    String parentPath = path.substring(0, path.lastIndexOf('/'));
    if (spec.at(parentPath).isMissingNode()) {
      setAt(spec, parentPath, SpecJson.MAPPER.createObjectNode());
    }
    return spec.at(parentPath);
  }

  private static String lastPart(String path) {
    return path.substring(path.lastIndexOf('/') + 1);
  }

  private static boolean isIndexIn(ArrayNode list, String name) {
    return name.matches("\\d{1,4}") && Integer.parseInt(name) < list.size();
  }
}
