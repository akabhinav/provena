package com.provena.models.completion.rules;

import com.provena.models.completion.model.ModelAnswer;
import com.provena.models.completion.model.ModelSettings.CatalogModel;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Turns tokens into money. */
public final class PriceRules {

  private static final BigDecimal MILLION = new BigDecimal(1_000_000);
  private static final int DECIMALS = 6;

  private PriceRules() {}

  public static BigDecimal cost(CatalogModel model, ModelAnswer answer, BigDecimal exchangeRate) {
    BigDecimal input = model.inputPrice().multiply(BigDecimal.valueOf(answer.inputTokens()));
    BigDecimal output = model.outputPrice().multiply(BigDecimal.valueOf(answer.outputTokens()));
    return input.add(output).multiply(exchangeRate).divide(MILLION, DECIMALS, RoundingMode.UP);
  }
}
