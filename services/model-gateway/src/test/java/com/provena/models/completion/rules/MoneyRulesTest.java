package com.provena.models.completion.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.provena.contract.completion.MoneyLevel;
import com.provena.models.completion.model.MoneyLimit;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MoneyRulesTest {

  private static final MoneyLimit LIMIT = new MoneyLimit(new BigDecimal(100), "INR", 80);

  @Test
  void amountsInOtherCurrenciesCountToo() {
    Map<String, BigDecimal> rates = Map.of("USD", BigDecimal.ONE, "INR", new BigDecimal(88));
    Map<String, BigDecimal> amounts = Map.of("USD", BigDecimal.TWO, "INR", new BigDecimal(44));

    assertThat(MoneyRules.total(amounts, "INR", rates)).isEqualByComparingTo("220");
    assertThat(MoneyRules.total(amounts, "USD", rates)).isEqualByComparingTo("2.5");
  }

  @Test
  void peopleAreWarnedBeforeTheLimit() {
    assertThat(MoneyRules.levelOf(new BigDecimal("79.99"), LIMIT)).isEqualTo(MoneyLevel.FINE);
    assertThat(MoneyRules.levelOf(new BigDecimal(80), LIMIT)).isEqualTo(MoneyLevel.CLOSE);
    assertThat(MoneyRules.levelOf(new BigDecimal(100), LIMIT)).isEqualTo(MoneyLevel.REACHED);
    assertThat(MoneyRules.levelOf(new BigDecimal(100), null)).isEqualTo(MoneyLevel.FINE);
  }
}
