package com.provena.spec;

import java.util.Map;

/** What the model and the policy need to know about a tool. It never includes credentials. */
public record ToolDescription(
    String name,
    String description,
    Map<String, Object> inputSchema,
    ToolRisk risk,
    boolean returnsOutsideText) {

  public boolean isWrite() {
    return risk != ToolRisk.READ;
  }
}
