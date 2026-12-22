package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/** One edit to a spec. Path is a JSON pointer, such as /limits/steps. */
public record SpecChange(Kind kind, String path, @Nullable Object value) {

  /** What the edit does. "add" appends to a list. */
  public enum Kind {
    @JsonProperty("set")
    SET,
    @JsonProperty("add")
    ADD,
    @JsonProperty("remove")
    REMOVE
  }
}
