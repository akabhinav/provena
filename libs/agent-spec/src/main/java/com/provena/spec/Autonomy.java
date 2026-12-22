package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How much a tool may do without a person. */
public enum Autonomy {
  @JsonProperty("suggest")
  SUGGEST,
  @JsonProperty("ask_first")
  ASK_FIRST,
  @JsonProperty("act")
  ACT
}
