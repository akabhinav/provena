package com.provena.spec;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Finds the places in a step that are filled with values from before, such as {{input.id}}. */
public final class Places {

  public static final Pattern PLACE = Pattern.compile("\\{\\{\\s*([\\w.-]+)\\s*}}");

  private Places() {}

  /** The paths in all texts of a value, also inside lists and groups. */
  public static Set<String> in(@Nullable Object value) {
    Set<String> found = new LinkedHashSet<>();
    collect(value, found);
    return found;
  }

  private static void collect(@Nullable Object value, Set<String> found) {
    switch (value) {
      case String text -> PLACE.matcher(text).results().forEach(place -> found.add(place.group(1)));
      case Map<?, ?> map -> map.values().forEach(inner -> collect(inner, found));
      case List<?> list -> list.forEach(inner -> collect(inner, found));
      case null, default -> {
        // Numbers and empty values hold no places.
      }
    }
  }
}
