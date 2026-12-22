package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How capable, and how costly, a model the agent needs. */
public enum ModelTier {
  @JsonProperty("fast")
  FAST,
  @JsonProperty("balanced")
  BALANCED,
  @JsonProperty("deep")
  DEEP
}
