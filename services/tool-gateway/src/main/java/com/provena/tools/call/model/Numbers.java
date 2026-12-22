package com.provena.tools.call.model;

import com.provena.spec.ArgumentCheck;
import java.math.BigDecimal;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Reads numbers exactly from JSON values. */
public final class Numbers {

  private Numbers() {}

  public static Optional<BigDecimal> read(@Nullable Object value) {
    if (value == null) {
      return Optional.empty();
    }
    try {
      BigDecimal number = new BigDecimal(value.toString().strip());
      return ArgumentCheck.isTooLong(number) ? Optional.empty() : Optional.of(number);
    } catch (NumberFormatException notANumber) {
      return Optional.empty();
    }
  }
}
