package com.provena.studio.testing.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Test cases from a table: what somebody asks, and what a good answer says. */
public record ImportCases(@NotEmpty @Size(max = 200) List<@Valid Row> rows) {

  /** One line of the table. */
  public record Row(
      @NotBlank @Size(max = 10_000) String input, @NotBlank @Size(max = 1_500) String answer) {}
}
