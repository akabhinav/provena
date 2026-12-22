package com.provena.spec;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/** The most an agent may spend alone, in one action and in one day. */
public record SpendLimit(
    String field, BigDecimal max, @JsonProperty("per_day") BigDecimal perDay, String currency) {}
