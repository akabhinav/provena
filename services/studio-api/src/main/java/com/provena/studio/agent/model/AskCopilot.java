package com.provena.studio.agent.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** What a person says to the copilot, and the draft that is on their screen. */
public record AskCopilot(
    @NotBlank @Size(max = 8000) String message,
    @NotNull JsonNode spec,
    @Nullable List<Turn> earlier) {

  public AskCopilot {
    earlier = earlier == null ? List.of() : earlier;
  }

  /** An earlier message in the same talk. */
  public record Turn(boolean isPerson, String text) {}
}
