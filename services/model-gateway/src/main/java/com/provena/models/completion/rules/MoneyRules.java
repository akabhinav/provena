package com.provena.models.completion.rules;

import com.provena.contract.completion.MoneyLevel;
import com.provena.models.completion.model.MoneyLimit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Compares what was spent with the limit in money. */
public final class MoneyRules {

  private static final int DECIMALS = 6;
  private static final BigDecimal HUNDRED = new BigDecimal(100);

  private MoneyRules() {}

  /** Adds up amounts in several currencies. The rates say how much of each one makes one dollar. */
  public static BigDecimal total(
      Map<String, BigDecimal> amounts, String currency, Map<String, BigDecimal> rates) {
    BigDecimal wanted = rates.get(currency);
    return amounts.entrySet().stream()
        .map(amount ->
            amount
                .getValue()
                .multiply(wanted)
                .divide(rates.get(amount.getKey()), DECIMALS, RoundingMode.UP))
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  public static MoneyLevel levelOf(BigDecimal spent, @Nullable MoneyLimit limit) {
    if (limit == null) {
      return MoneyLevel.FINE;
    }
    if (spent.compareTo(limit.perMonth()) >= 0) {
      return MoneyLevel.REACHED;
    }
    BigDecimal warning = limit.perMonth().multiply(BigDecimal.valueOf(limit.warnAt()));
    return spent.multiply(HUNDRED).compareTo(warning) >= 0 ? MoneyLevel.CLOSE : MoneyLevel.FINE;
  }
}
