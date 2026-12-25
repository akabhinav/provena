package com.provena.runtime.value.rules;

import com.provena.runtime.value.model.Saved;
import com.provena.runtime.value.model.WorkByHand;
import com.provena.runtime.value.model.WorkDone;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** How the value of an agent is counted. Everything that costs something is taken off. */
public final class ValueRules {

  private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);
  private static final int MONEY_DIGITS = 2;
  private static final int EXACT_DIGITS = 8;

  private ValueRules() {}

  /** Only finished cases save time. The minutes that people spent on approvals are taken off. */
  public static Saved savedBy(WorkDone work, WorkByHand byHand) {
    BigDecimal withoutAgent = byHand.minutesPerCase().multiply(BigDecimal.valueOf(work.cases()));
    BigDecimal withAgent =
        byHand.minutesPerApproval().multiply(BigDecimal.valueOf(work.approvals()));
    BigDecimal hours =
        withoutAgent
            .subtract(withAgent)
            .divide(MINUTES_PER_HOUR, EXACT_DIGITS, RoundingMode.HALF_UP);
    BigDecimal money = hours.multiply(byHand.costPerHour()).subtract(work.modelCost());
    return new Saved(
        hours.setScale(1, RoundingMode.HALF_UP),
        money.setScale(MONEY_DIGITS, RoundingMode.HALF_UP));
  }
}
