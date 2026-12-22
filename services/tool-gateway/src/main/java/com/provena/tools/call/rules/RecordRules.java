package com.provena.tools.call.rules;

import com.provena.spec.RecordCheck;
import com.provena.tools.call.model.Numbers;
import com.provena.tools.call.model.PolicyFacts;
import java.math.BigDecimal;
import java.util.Optional;

/** Compares the values an agent chose with the app's own records. */
public final class RecordRules {

  private RecordRules() {}

  /**
   * Returns the first difference in plain words. A record that cannot be read counts as a
   * difference.
   */
  public static Optional<String> firstMismatch(PolicyFacts facts) {
    return facts.grant().verify().stream()
        .map(check -> mismatch(check, facts))
        .flatMap(Optional::stream)
        .findFirst();
  }

  private static Optional<String> mismatch(RecordCheck check, PolicyFacts facts) {
    Object chosen = facts.arguments().get(check.field());
    Object recorded = facts.records().get(check.record());
    if (recorded == null) {
      return Optional.of(
          "The record " + check.record() + " could not be read, so this is not confirmed");
    }
    if (chosen == null) {
      return Optional.of("The value " + check.field() + " is missing");
    }
    return fits(check.rule(), chosen, recorded)
        ? Optional.empty()
        : Optional.of(
            "%s is %s, but the record %s says %s"
                .formatted(check.field(), chosen, check.record(), recorded));
  }

  private static boolean fits(RecordCheck.Rule rule, Object chosen, Object recorded) {
    Optional<BigDecimal> chosenNumber = Numbers.read(chosen);
    Optional<BigDecimal> recordedNumber = Numbers.read(recorded);
    boolean areNumbers = chosenNumber.isPresent() && recordedNumber.isPresent();
    return switch (rule) {
      case EQUALS ->
          areNumbers
              ? chosenNumber.get().compareTo(recordedNumber.get()) == 0
              : chosen.toString().equals(recorded.toString());
      case AT_MOST -> areNumbers && chosenNumber.get().compareTo(recordedNumber.get()) <= 0;
    };
  }
}
