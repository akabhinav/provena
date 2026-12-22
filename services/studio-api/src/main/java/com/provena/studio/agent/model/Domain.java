package com.provena.studio.agent.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** The part of a company that a ready example is for. */
public enum Domain {
  @JsonProperty("hr")
  HR,
  @JsonProperty("payroll")
  PAYROLL,
  @JsonProperty("it")
  IT,
  @JsonProperty("finance")
  FINANCE,
  @JsonProperty("procurement")
  PROCUREMENT,
  @JsonProperty("support")
  SUPPORT,
  @JsonProperty("sales")
  SALES,
  @JsonProperty("legal")
  LEGAL,
  @JsonProperty("marketing")
  MARKETING,
  @JsonProperty("operations")
  OPERATIONS
}
