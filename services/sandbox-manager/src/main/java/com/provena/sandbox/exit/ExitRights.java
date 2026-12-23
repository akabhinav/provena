package com.provena.sandbox.exit;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Knows which sites each running sandbox may reach. The right ends with the sandbox. */
@Component
public class ExitRights {

  private static final int PASSWORD_BYTES = 24;

  private final Map<String, Right> rights = new ConcurrentHashMap<>();
  private final SecureRandom random = new SecureRandom();

  private record Right(String password, List<String> sites, List<URI> gateways) {}

  /** The gateways are our own servers, so only their exact addresses are open. */
  public String open(String sandbox, List<String> sites, List<URI> gateways) {
    byte[] bytes = new byte[PASSWORD_BYTES];
    random.nextBytes(bytes);
    String password = HexFormat.of().formatHex(bytes);
    rights.put(sandbox, new Right(password, List.copyOf(sites), List.copyOf(gateways)));
    return password;
  }

  public void close(String sandbox) {
    rights.remove(sandbox);
  }

  public boolean mayReach(@Nullable String authorization, String host) {
    return rightOf(authorization)
        .filter(right -> right.sites().stream().anyMatch(site -> isSiteOrBelow(host, site)))
        .isPresent();
  }

  public boolean isGateway(@Nullable String authorization, String host, int port) {
    return rightOf(authorization).stream()
        .flatMap(right -> right.gateways().stream())
        .anyMatch(gateway -> gateway.getHost().equals(host) && gateway.getPort() == port);
  }

  /** The header holds the name and the password of the sandbox, as every proxy expects it. */
  private Optional<Right> rightOf(@Nullable String authorization) {
    if (authorization == null || !authorization.startsWith("Basic ")) {
      return Optional.empty();
    }
    String[] parts;
    try {
      byte[] decoded =
          Base64.getDecoder().decode(authorization.substring("Basic ".length()).strip());
      parts = new String(decoded, StandardCharsets.UTF_8).split(":", 2);
    } catch (IllegalArgumentException broken) {
      return Optional.empty();
    }
    return Optional.ofNullable(rights.get(parts[0]))
        .filter(right -> parts.length == 2)
        .filter(right ->
            MessageDigest.isEqual(
                right.password().getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8)));
  }

  private boolean isSiteOrBelow(String host, String site) {
    String wanted = host.toLowerCase(Locale.ROOT);
    String allowed = site.toLowerCase(Locale.ROOT);
    return wanted.equals(allowed) || wanted.endsWith("." + allowed);
  }
}
