package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Whether an agent only suggests, really acts, or runs against prepared answers. In a trial it
 * reads the real apps, but its actions are only written down.
 */
public enum RunMode {
  @JsonProperty("suggest")
  SUGGEST,
  @JsonProperty("live")
  LIVE,
  @JsonProperty("test")
  TEST,
  @JsonProperty("trial")
  TRIAL
}
