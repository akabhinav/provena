package com.provena.sandbox.exit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Knows which sites each running sandbox may reach. The right ends with the sandbox. */
@Component
public class ExitRights {

  private static final int PASSWORD_BYTES = 24;

  private final Map<String, Right> rights = new ConcurrentHashMap<>();
  private final SecureRandom random = new SecureRandom();

  private record Right(String password, List<String> sites) {}

  public String open(String sandbox, List<String> sites) {
    byte[] bytes = new byte[PASSWORD_BYTES];
    random.nextBytes(bytes);
    String password = HexFormat.of().formatHex(bytes);
    rights.put(sandbox, new Right(password, List.copyOf(sites)));
    return password;
  }

  public void close(String sandbox) {
    rights.remove(sandbox);
  }

  /** The header holds the name and the password of the sandbox, as every proxy expects it. */
  public boolean mayReach(@Nullable String authorization, String host) {
    if (authorization == null || !authorization.startsWith("Basic ")) {
      return false;
    }
    String[] parts;
    try {
      byte[] decoded =
          Base64.getDecoder().decode(authorization.substring("Basic ".length()).strip());
      parts = new String(decoded, StandardCharsets.UTF_8).split(":", 2);
    } catch (IllegalArgumentException broken) {
      return false;
    }
    Right right = rights.get(parts[0]);
    return right != null
        && parts.length == 2
        && MessageDigest.isEqual(
            right.password().getBytes(StandardCharsets.UTF_8),
            parts[1].getBytes(StandardCharsets.UTF_8))
        && right.sites().stream().anyMatch(site -> isSiteOrBelow(host, site));
  }

  private boolean isSiteOrBelow(String host, String site) {
    String wanted = host.toLowerCase(Locale.ROOT);
    String allowed = site.toLowerCase(Locale.ROOT);
    return wanted.equals(allowed) || wanted.endsWith("." + allowed);
  }
}
