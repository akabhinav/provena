package com.provena.spec;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Gives one exact action a fingerprint, so an approval cannot be used for anything else. */
public final class ActionFingerprint {

  private ActionFingerprint() {}

  public static String of(String tool, Map<String, Object> arguments) {
    String action = tool + "\n" + canonical(arguments);
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256").digest(action.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  /** The same values give the same text, whatever their order or number format. */
  static String canonical(Object value) {
    return switch (value) {
      case null -> "null";
      case Map<?, ?> map -> canonicalMap(map);
      case Collection<?> list ->
          list.stream()
              .map(ActionFingerprint::canonical)
              .collect(Collectors.joining(",", "[", "]"));
      case Number number -> plainNumber(number);
      case Boolean flag -> flag.toString();
      default -> SpecJson.write(value.toString());
    };
  }

  private static String canonicalMap(Map<?, ?> map) {
    Map<String, String> sorted = new TreeMap<>();
    map.forEach((key, value) -> sorted.put(key.toString(), canonical(value)));
    return sorted.entrySet().stream()
        .map(entry -> SpecJson.write(entry.getKey()) + ":" + entry.getValue())
        .collect(Collectors.joining(",", "{", "}"));
  }

  private static String plainNumber(Number number) {
    BigDecimal exact = new BigDecimal(number.toString());
    if (exact.signum() == 0) {
      return "0";
    }
    // Written out in full, a number such as 1e999999999 would fill the whole memory.
    BigDecimal shortest = exact.stripTrailingZeros();
    return ArgumentCheck.isTooLong(shortest) ? shortest.toString() : shortest.toPlainString();
  }
}
