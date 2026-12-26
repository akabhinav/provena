package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A spec with the exact tool descriptions it was tested with. This is what gets signed.
 *
 * @param companyRules what every agent of the company had to follow when this version was made
 */
public record AgentBundle(
    UUID agentId,
    int version,
    AgentSpec spec,
    List<ToolDescription> tools,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String companyRules) {

  public AgentBundle(UUID agentId, int version, AgentSpec spec, List<ToolDescription> tools) {
    this(agentId, version, spec, tools, null);
  }

  public Optional<ToolDescription> tool(String name) {
    return tools.stream().filter(tool -> tool.name().equals(name)).findFirst();
  }
}
