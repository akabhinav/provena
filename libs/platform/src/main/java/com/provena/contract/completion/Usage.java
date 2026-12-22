package com.provena.contract.completion;

import java.math.BigDecimal;

/** What a call used and what it cost. */
public record Usage(long inputTokens, long outputTokens, BigDecimal cost, String currency) {
  public long totalTokens() {
    return inputTokens + outputTokens;
  }
}
