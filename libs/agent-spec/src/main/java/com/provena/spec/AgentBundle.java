package com.provena.spec;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A spec with the exact tool descriptions it was tested with. This is what gets signed. */
public record AgentBundle(UUID agentId, int version, AgentSpec spec, List<ToolDescription> tools) {

  public Optional<ToolDescription> tool(String name) {
    return tools.stream().filter(tool -> tool.name().equals(name)).findFirst();
  }
}
