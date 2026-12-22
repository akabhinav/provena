package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The mode a newly published agent starts in. */
public record Rollout(@JsonProperty("start_in") RunMode startIn) {
  public Rollout {
    startIn = startIn == null ? RunMode.SUGGEST : startIn;
  }
}
