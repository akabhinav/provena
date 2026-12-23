package com.provena.contract.completion;

import java.math.BigDecimal;

/** What all model calls of one run used together, in the currency of the run. */
public record RunUsage(long tokens, BigDecimal cost) {
  public static final RunUsage NOTHING = new RunUsage(0, BigDecimal.ZERO);
}
