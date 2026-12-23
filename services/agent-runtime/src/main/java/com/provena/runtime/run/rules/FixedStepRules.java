package com.provena.runtime.run.rules;

import com.provena.spec.FixedStep;
import com.provena.spec.Places;
import com.provena.spec.SpecJson;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import org.jspecify.annotations.Nullable;

/** Fills in values and picks the next step of a fixed workflow. */
public final class FixedStepRules {

  /** The steps that have not run yet, although a later round can read them. */
  public static final String NOT_YET = "not yet";

  private static final String NOTHING_YET = "(nothing yet)";
  private static final long LONGEST_WAIT = 43_200;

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

  /** Text for a model. If it may come from outside, it gets a frame, so it cannot give orders. */
  public static String fillPrompt(
      String prompt, Map<String, Object> known, boolean mayBeFromOutside) {
    return Places.PLACE
        .matcher(prompt)
        .replaceAll(place -> {
          Object value = lookUpText(place.group(1), known);
          String text = value instanceof String said ? said : SpecJson.write(value);
          boolean isHarmless = value instanceof Number || value instanceof Boolean;
          return Matcher.quoteReplacement(
              mayBeFromOutside && !isHarmless ? PromptRules.frameOutsideText(text) : text);
        });
  }

  /** The task of another agent. In a first round it may name a result that is still to come. */
  public static String fillTask(String task, Map<String, Object> known) {
    return Places.PLACE
        .matcher(task)
        .replaceAll(
            place -> Matcher.quoteReplacement(String.valueOf(lookUpText(place.group(1), known))));
  }

  public static List<?> itemsOf(FixedStep step, Map<String, Object> known) {
    Object items = fill(step.items(), known);
    if (items instanceof List<?> list) {
      return list;
    }
    throw new MissingValueException(step.items() + " as a list");
  }

  /** How many tools or agents a step will use. */
  public static int callsIn(FixedStep step, Map<String, Object> known) {
    return step.kind() == FixedStep.Kind.EACH
        ? itemsOf(step, known).size()
        : step.allCalls().size();
  }

  public static long minutesOf(FixedStep step, Map<String, Object> known) {
    String minutes = String.valueOf(fill(step.minutes(), known));
    try {
      return Math.clamp(new BigDecimal(minutes).longValue(), 0, LONGEST_WAIT);
    } catch (NumberFormatException notANumber) {
      throw new MissingValueException(step.minutes() + " as a number of minutes");
    }
  }

  public static Optional<FixedStep> find(List<FixedStep> steps, @Nullable String id) {
    return steps.stream().filter(step -> step.id().equals(id)).findFirst();
  }

  private static @Nullable Object fillText(String text, Map<String, Object> known) {
    Matcher whole = Places.PLACE.matcher(text);
    if (whole.matches()) {
      return lookUp(whole.group(1), known);
    }
    return Places.PLACE
        .matcher(text)
        .replaceAll(
            place -> Matcher.quoteReplacement(String.valueOf(lookUp(place.group(1), known))));
  }

  private static Object lookUpText(String path, Map<String, Object> known) {
    String[] parts = path.split("\\.");
    boolean isStillToCome =
        parts.length > 1
            && "steps".equals(parts[0])
            && known.get(NOT_YET) instanceof Set<?> later
            && later.contains(parts[1]);
    return isStillToCome ? NOTHING_YET : lookUp(path, known);
  }

  /** A missing value stops the run. Carrying on with an empty amount would be worse. */
  private static Object lookUp(String path, Map<String, Object> known) {
    Object current = known;
    for (String part : path.split("\\.")) {
      current =
          switch (current) {
            case Map<?, ?> map -> map.get(part);
            case List<?> list when isPlaceIn(list, part) -> list.get(Integer.parseInt(part));
            case null, default -> null;
          };
    }
    if (current == null) {
      throw new MissingValueException(path);
    }
    return current;
  }

  /** The first item of a list is 0, such as {{steps.find.people.0.name}}. */
  private static boolean isPlaceIn(List<?> list, String part) {
    return part.matches("\\d{1,6}") && Integer.parseInt(part) < list.size();
  }

  /** A step needs a value that no earlier step gave. */
  public static class MissingValueException extends RuntimeException {
    public MissingValueException(String path) {
      super("No earlier step gave the value " + path);
    }
  }
}
