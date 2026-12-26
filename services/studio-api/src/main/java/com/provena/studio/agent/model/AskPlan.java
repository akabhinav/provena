package com.provena.studio.agent.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * What a person wants an agent to do, and what they answered to the questions about it.
 *
 * @param before the plan that they saw last, if they want something in it to be different
 */
public record AskPlan(
    @NotBlank @Size(max = 8000) String wish,
    @Nullable @Size(max = 10) List<Reply> replies,
    @Nullable JsonNode before) {

  public AskPlan {
    replies = replies == null ? List.of() : replies;
  }

  /** A question of the planner, and what the person said to it. */
  public record Reply(
      @NotNull @Size(max = 1000) String question, @NotNull @Size(max = 2000) String answer) {}
}
