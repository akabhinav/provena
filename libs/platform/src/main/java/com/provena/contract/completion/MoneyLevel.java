package com.provena.contract.completion;

/** How close a company is to its spending limit. The order matters: later is worse. */
public enum MoneyLevel {
  FINE,
  CLOSE,
  REACHED
}
