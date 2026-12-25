package com.provena.runtime.value.model;

import java.math.BigDecimal;

/** Time and money that the company did not spend. Both can be below zero. */
public record Saved(BigDecimal hours, BigDecimal money) {}
