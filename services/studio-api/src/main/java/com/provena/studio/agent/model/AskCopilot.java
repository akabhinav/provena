package com.provena.studio.agent.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * What a person says to the copilot, and the draft that is on their screen.
 *
 * @param wentWrong reports of tests or real runs that the copilot should find a fix for
 */
public record AskCopilot(
    @NotBlank @Size(max = 8000) String message,
    @NotNull JsonNode spec,
    @Nullable List<Turn> earlier,
    @Nullable @Size(max = 20) List<@Size(max = 2000) String> wentWrong) {

  public AskCopilot {
    earlier = earlier == null ? List.of() : earlier;
    wentWrong = wentWrong == null ? List.of() : wentWrong;
  }

  /** An earlier message in the same talk. */
  public record Turn(boolean isPerson, String text) {}
}
