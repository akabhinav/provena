package com.provena.runtime.trial.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Old cases that an agent shall work through again. */
public record NewTrial(
    @NotBlank @Size(max = 120) String name, @NotEmpty @Size(max = 100) List<@Valid OldCase> cases) {

  /** What came in back then, and what people decided about it. */
  public record OldCase(
      @NotBlank @Size(max = 20_000) String input, @NotBlank @Size(max = 4_000) String peopleDid) {}
}
