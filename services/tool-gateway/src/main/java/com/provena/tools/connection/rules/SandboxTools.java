package com.provena.tools.connection.rules;

import com.provena.spec.ToolRisk;
import com.provena.tools.connection.model.Tool;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The tools that come with a sandbox connection. */
public final class SandboxTools {

  private SandboxTools() {}

  public static List<Tool> forConnection(UUID connectionId) {
    return List.of(
        tool(
            connectionId,
            "code.run",
            "Runs a short Python program in an isolated machine with no network. Print the result.",
            Map.of("code", Map.of("type", "string", "maxLength", 50_000))),
        tool(
            connectionId,
            "browser.run",
            "Performs steps on an allowed website and returns the visible text. "
                + "Each step is {open: url}, {click: text}, {fill: label, with: value} or {read: true}.",
            Map.of(
                "steps",
                Map.of("type", "array", "maxItems", 30, "items", Map.of("type", "object")))));
  }

  private static Tool tool(
      UUID connectionId, String name, String description, Map<String, Object> fields) {
    Map<String, Object> schema =
        Map.of(
            "type",
            "object",
            "properties",
            fields,
            "required",
            List.copyOf(fields.keySet()),
            "additionalProperties",
            false);
    // Code cannot reach anything outside. A browser can press buttons, so it counts as a write.
    ToolRisk risk = "code.run".equals(name) ? ToolRisk.READ : ToolRisk.WRITE;
    Tool.Route route = new Tool.Route(null, null, List.of(), null, null, name);
    return new Tool(name, connectionId, description, schema, risk, true, null, route);
  }
}
