package com.provena.contract.completion;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The model asks for a tool. It cannot use one by itself. Some providers want a locked note of
 * their own back with the result. Nobody else reads it.
 */
public record ToolRequest(
    String id, String name, Map<String, Object> arguments, @Nullable String providerNote) {

  public ToolRequest(String id, String name, Map<String, Object> arguments) {
    this(id, name, arguments, null);
  }
}
