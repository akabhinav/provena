package com.provena.runtime.run.rules;

import com.provena.spec.Condition;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Decides whether a condition of a fixed workflow is true. */
public final class ConditionRules {

  private ConditionRules() {}

  public static boolean isTrue(Condition condition, Map<String, Object> known) {
    if (!condition.all().isEmpty()) {
      return condition.all().stream().allMatch(part -> isTrue(part, known));
    }
    if (!condition.any().isEmpty()) {
      return condition.any().stream().anyMatch(part -> isTrue(part, known));
    }
    return switch (condition.is()) {
      case EQUAL -> order(condition, known) == 0;
      case NOT_EQUAL -> order(condition, known) != 0;
      case MORE_THAN -> order(condition, known) > 0;
      case LESS_THAN -> order(condition, known) < 0;
      case CONTAINS -> contains(condition, known);
      case IS_EMPTY -> isEmpty(condition.left(), known);
      case IS_NOT_EMPTY -> !isEmpty(condition.left(), known);
    };
  }

  private static int order(Condition condition, Map<String, Object> known) {
    String left = String.valueOf(FixedStepRules.fill(condition.left(), known));
    String right = String.valueOf(FixedStepRules.fill(condition.right(), known));
    try {
      return new BigDecimal(left).compareTo(new BigDecimal(right));
    } catch (NumberFormatException notNumbers) {
      return left.compareTo(right);
    }
  }

  private static boolean contains(Condition condition, Map<String, Object> known) {
    Object left = FixedStepRules.fill(condition.left(), known);
    String wanted = lower(FixedStepRules.fill(condition.right(), known));
    return left instanceof List<?> list
        ? list.stream().anyMatch(item -> lower(item).equals(wanted))
        : lower(left).contains(wanted);
  }

  /** This is the one question about a value that may be missing. */
  private static boolean isEmpty(@Nullable Object side, Map<String, Object> known) {
    try {
      return switch (FixedStepRules.fill(side, known)) {
        case null -> true;
        case String text -> text.isBlank();
        case List<?> list -> list.isEmpty();
        case Map<?, ?> map -> map.isEmpty();
        default -> false;
      };
    } catch (FixedStepRules.MissingValueException missing) {
      return true;
    }
  }

  private static String lower(@Nullable Object value) {
    return String.valueOf(value).toLowerCase(Locale.ROOT);
  }
}
