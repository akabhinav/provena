package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How much harm a tool could do. */
public enum ToolRisk {
  @JsonProperty("read")
  READ,
  @JsonProperty("write")
  WRITE,
  @JsonProperty("money")
  MONEY
}
