package com.provena.runtime.run.rules;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds and hides personal data. It prefers to hide too much. */
public final class PersonalData {

  private static final Map<Pattern, String> PATTERNS =
      Map.of(
          Pattern.compile("(?<![\\w.+-])[\\w.+-]++@[\\w-]++\\.[\\w.-]+"), "[email]",
          Pattern.compile("\\b[A-Z]{5}\\d{4}[A-Z]\\b"), "[tax ID]",
          Pattern.compile("(?<![\\d.])\\+?\\d{1,3}[ -]?[6-9]\\d{4}[ -]?\\d{5}(?![\\d.])"),
              "[phone]",
          Pattern.compile("(?<![\\d.])[2-9]\\d{3} \\d{4} \\d{4}(?![\\d.])"), "[national ID]");
  private static final Pattern CARD = Pattern.compile("(?<![\\d.])(?:\\d[ -]?){13,19}(?![\\d.])");

  private PersonalData() {}

  public static String mask(String text) {
    String masked =
        CARD.matcher(text)
            .replaceAll(found -> isCard(found.group()) ? "[card number]" : found.group());
    for (Map.Entry<Pattern, String> pattern : PATTERNS.entrySet()) {
      masked =
          pattern.getKey().matcher(masked).replaceAll(Matcher.quoteReplacement(pattern.getValue()));
    }
    return masked;
  }

  /** Card numbers carry a check digit, so invoice numbers of the same length are left alone. */
  private static boolean isCard(String text) {
    String digits = text.replaceAll("\\D", "");
    int sum = 0;
    for (int index = 0; index < digits.length(); index++) {
      int digit = digits.charAt(digits.length() - 1 - index) - '0';
      int counted = index % 2 == 0 ? digit : digit * 2;
      sum += counted > 9 ? counted - 9 : counted;
    }
    return sum % 10 == 0;
  }
}
