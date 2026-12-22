package com.provena.runtime.run.rules;

import com.provena.spec.FixedStep;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Fills in values and picks the next step of a fixed workflow. */
public final class FixedStepRules {

  private static final Pattern PLACE = Pattern.compile("\\{\\{\\s*([\\w.-]+)\\s*}}");

  private FixedStepRules() {}

  /** A text that is only one place keeps its type, so an amount stays a number. */
  public static @Nullable Object fill(@Nullable Object value, Map<String, Object> known) {
    return switch (value) {
      case String text -> fillText(text, known);
      case Map<?, ?> map -> {
        Map<String, Object> filled = new LinkedHashMap<>();
        map.forEach((key, inner) -> filled.put(key.toString(), fill(inner, known)));
        yield filled;
      }
      case List<?> list -> list.stream().map(item -> fill(item, known)).toList();
      case null -> null;
      default -> value;
    };
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> fillAll(Map<String, Object> values, Map<String, Object> known) {
    return (Map<String, Object>) fill(values, known);
  }

  public static boolean isTrue(FixedStep.Condition condition, Map<String, Object> known) {
    Object left = fill(condition.left(), known);
    Object right = fill(condition.right(), known);
    int order = compare(left, right);
    return switch (condition.is()) {
      case EQUAL -> order == 0;
      case NOT_EQUAL -> order != 0;
      case MORE_THAN -> order > 0;
      case LESS_THAN -> order < 0;
    };
  }

  public static Optional<FixedStep> find(List<FixedStep> steps, @Nullable String id) {
    return steps.stream().filter(step -> step.id().equals(id)).findFirst();
  }

  private static @Nullable Object fillText(String text, Map<String, Object> known) {
    Matcher whole = PLACE.matcher(text);
    if (whole.matches()) {
      return lookUp(whole.group(1), known);
    }
    return PLACE
        .matcher(text)
        .replaceAll(
            place -> Matcher.quoteReplacement(String.valueOf(lookUp(place.group(1), known))));
  }

  /** A missing value stops the run. Carrying on with an empty amount would be worse. */
  private static Object lookUp(String path, Map<String, Object> known) {
    Object current = known;
    for (String part : path.split("\\.")) {
      current = current instanceof Map<?, ?> map ? map.get(part) : null;
    }
    if (current == null) {
      throw new MissingValueException(path);
    }
    return current;
  }

  private static int compare(@Nullable Object left, @Nullable Object right) {
    try {
      return new BigDecimal(String.valueOf(left)).compareTo(new BigDecimal(String.valueOf(right)));
    } catch (NumberFormatException notNumbers) {
      return String.valueOf(left).compareTo(String.valueOf(right));
    }
  }

  /** A step needs a value that no earlier step gave. */
  public static class MissingValueException extends RuntimeException {
    public MissingValueException(String path) {
      super("No earlier step gave the value " + path);
    }
  }
}
