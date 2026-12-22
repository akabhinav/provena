package com.provena.sandbox.exit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** The first lines of a proxy request. A tunnel carries encrypted traffic that we do not read. */
record ProxyRequest(
    String method,
    String target,
    String host,
    int port,
    @Nullable String authorization,
    String otherHeaders) {

  private static final int WEB = 80;
  private static final int SECURE_WEB = 443;

  /** The host is written again from the checked address, so nobody can name another site there. */
  private static final Set<String> NOT_PASSED_ON = Set.of("proxy-connection", "connection", "host");

  static ProxyRequest read(InputStream stream, int longest) throws IOException {
    String[] lines = readHead(stream, longest).split("\r\n");
    String[] first = lines[0].split(" ");
    if (first.length != 3) {
      throw new IOException("This is not a proxy request");
    }
    String authorization = null;
    StringBuilder others = new StringBuilder();
    for (int index = 1; index < lines.length; index++) {
      String name = lines[index].split(":", 2)[0].toLowerCase(Locale.ROOT);
      if ("proxy-authorization".equals(name)) {
        authorization = lines[index].split(":", 2)[1].strip();
      } else if (!NOT_PASSED_ON.contains(name)) {
        others.append(lines[index]).append("\r\n");
      }
    }
    URI address = addressIn(first[0], first[1]);
    int port = address.getPort() == -1 ? WEB : address.getPort();
    if (address.getHost() == null) {
      throw new IOException("The request names no site");
    }
    return new ProxyRequest(
        first[0], first[1], address.getHost(), port, authorization, others.toString());
  }

  boolean isTunnel() {
    return "CONNECT".equals(method);
  }

  /** Websites need no other port. Mail servers, for example, must not hear from a sandbox. */
  boolean isWebPort() {
    return port == WEB || port == SECURE_WEB;
  }

  URI addressToCheck() {
    return URI.create("https://" + host);
  }

  /** The site gets the request without the sandbox's password. One request uses one connection. */
  byte[] headForSite() {
    URI address = URI.create(target);
    String path =
        address.getRawPath() == null || address.getRawPath().isEmpty() ? "/" : address.getRawPath();
    String query = address.getRawQuery() == null ? "" : "?" + address.getRawQuery();
    String head =
        method
            + " "
            + path
            + query
            + " HTTP/1.1\r\nHost: "
            + host
            + (port == WEB ? "" : ":" + port)
            + "\r\n"
            + otherHeaders
            + "Connection: close\r\n\r\n";
    return head.getBytes(StandardCharsets.ISO_8859_1);
  }

  private static URI addressIn(String method, String target) throws IOException {
    try {
      return URI.create("CONNECT".equals(method) ? "https://" + target : target);
    } catch (IllegalArgumentException broken) {
      throw new IOException("The address cannot be read", broken);
    }
  }

  private static String readHead(InputStream stream, int longest) throws IOException {
    ByteArrayOutputStream head = new ByteArrayOutputStream();
    int matched = 0;
    while (matched < 4) {
      int next = stream.read();
      if (next == -1 || head.size() >= longest) {
        throw new IOException("The request has no end");
      }
      head.write(next);
      boolean isExpected = next == (matched % 2 == 0 ? '\r' : '\n');
      matched = isExpected ? matched + 1 : next == '\r' ? 1 : 0;
    }
    return head.toString(StandardCharsets.ISO_8859_1);
  }
}
