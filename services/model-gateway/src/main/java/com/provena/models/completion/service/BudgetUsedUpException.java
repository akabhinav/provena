package com.provena.models.completion.service;

import com.provena.platform.error.PlatformException;
import org.springframework.http.HttpStatus;

/** A total budget is used up. Waiting will not help, so nobody should retry. */
public class BudgetUsedUpException extends PlatformException {
  public BudgetUsedUpException(String message) {
    super(HttpStatus.PAYMENT_REQUIRED, "budget_used_up", message);
  }
}
