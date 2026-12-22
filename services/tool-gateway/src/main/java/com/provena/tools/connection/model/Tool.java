package com.provena.tools.connection.model;

import com.provena.spec.ToolDescription;
import com.provena.spec.ToolRisk;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One action in a connected app. */
public record Tool(
    String name,
    UUID connectionId,
    String description,
    Map<String, Object> inputSchema,
    ToolRisk risk,
    boolean returnsOutsideText,
    @Nullable String requiredRole,
    Route route) {

  public ToolDescription describe() {
    return new ToolDescription(name, description, inputSchema, risk, returnsOutsideText);
  }

  /** Where the action lives in the app, and how to find out later whether it happened. */
  public record Route(
      @Nullable String method,
      @Nullable String path,
      List<String> queryFields,
      @Nullable String repeatKeyHeader,
      @Nullable String lookUpPath,
      @Nullable String remoteName) {}
}
