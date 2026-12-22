package com.provena.tools.connection.model;

import org.jspecify.annotations.Nullable;

/** An OpenAPI file to read tools from. It is empty for MCP servers, which list their own tools. */
public record ImportRequest(@Nullable String openApi) {}
