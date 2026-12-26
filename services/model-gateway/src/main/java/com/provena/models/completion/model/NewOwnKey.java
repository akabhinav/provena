package com.provena.models.completion.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A key as an admin typed it. */
public record NewOwnKey(
    @NotBlank
        @Size(min = 12, max = 500)
        @Pattern(regexp = "[!-~]+", message = "must not contain spaces")
        String key) {

  private static final int SHOWN = 4;

  public String ending() {
    return key.substring(key.length() - SHOWN);
  }

  @Override
  public String toString() {
    return "a key that ends in " + ending();
  }
}
