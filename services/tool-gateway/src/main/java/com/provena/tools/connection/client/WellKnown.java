package com.provena.tools.connection.client;

import java.net.URI;
import java.util.List;

/** The addresses where apps and sign-in servers describe themselves, the most exact one first. */
final class WellKnown {

  private WellKnown() {}

  static List<String> ofApp(URI app) {
    return at(app, "oauth-protected-resource");
  }

  static List<String> ofServer(URI server) {
    String host = server.getScheme() + "://" + server.getAuthority();
    String path = pathOf(server);
    String usual = at(server, "oauth-authorization-server").getFirst();
    if (path.isEmpty()) {
      return List.of(usual, host + "/.well-known/openid-configuration");
    }
    return List.of(
        usual,
        host + "/.well-known/openid-configuration" + path,
        host + path + "/.well-known/openid-configuration");
  }

  private static List<String> at(URI address, String name) {
    String base = address.getScheme() + "://" + address.getAuthority() + "/.well-known/" + name;
    String path = pathOf(address);
    return path.isEmpty() ? List.of(base) : List.of(base + path, base);
  }

  private static String pathOf(URI address) {
    String path = address.getPath() == null ? "" : address.getPath();
    return path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
  }
}
