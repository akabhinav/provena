package com.provena.runtime.run.model;

import com.provena.spec.ToolDescription;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** A design whose prompt somebody wants to read, with the tools and rules that go with it. */
public record PromptQuestion(
    @NotNull JsonNode spec, @Nullable List<ToolDescription> tools, @Nullable String companyRules) {

  public PromptQuestion {
    tools = tools == null ? List.of() : tools;
  }
}
