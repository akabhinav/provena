package com.provena.runtime.channel.rules;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Decides whether the writer of an email is on the list of a channel. */
public final class SenderRules {

  private SenderRules() {}

  /** The one address in a "From" line, without the name. Two addresses count as none. */
  public static Optional<String> addressIn(String from) {
    try {
      InternetAddress[] found = InternetAddress.parse(from, true);
      boolean isOne = found.length == 1 && !found[0].isGroup();
      return isOne ? Optional.of(found[0].getAddress().toLowerCase(Locale.ROOT)) : Optional.empty();
    } catch (AddressException unreadable) {
      return Optional.empty();
    }
  }

  /** The list holds whole addresses, or domains such as "@example.com". */
  public static boolean isAllowed(String address, List<String> allowed) {
    String domain = address.substring(address.lastIndexOf('@') + 1);
    return allowed.stream()
        .map(entry -> entry.strip().toLowerCase(Locale.ROOT))
        .anyMatch(entry ->
            entry.lastIndexOf('@') > 0
                ? entry.equals(address)
                : entry.replaceFirst("^@", "").equals(domain));
  }
}
