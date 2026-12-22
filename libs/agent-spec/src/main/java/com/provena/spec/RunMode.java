package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Whether an agent only suggests, really acts, or runs against prepared answers. */
public enum RunMode {
  @JsonProperty("suggest")
  SUGGEST,
  @JsonProperty("live")
  LIVE,
  @JsonProperty("test")
  TEST
}
