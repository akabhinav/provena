package com.provena.platform.http;

import java.net.InetAddress;
import java.util.List;

/** The addresses that never belong to a public website. The internet authorities reserve them. */
final class InsideRanges {

  private static final List<Range> RESERVED =
      List.of(
          Range.of("0.0.0.0", 8),
          // Shared by the customers of one internet provider, and by some clouds.
          Range.of("100.64.0.0", 10),
          Range.of("192.0.0.0", 24),
          Range.of("192.0.2.0", 24),
          Range.of("198.18.0.0", 15),
          Range.of("198.51.100.0", 24),
          Range.of("203.0.113.0", 24),
          Range.of("240.0.0.0", 4),
          Range.of("fc00::", 7),
          Range.of("2001:db8::", 32),
          // These carry a normal address inside, which could be a private one.
          Range.of("::", 96),
          Range.of("64:ff9b::", 32),
          Range.of("2001::", 32),
          Range.of("2002::", 16));

  private InsideRanges() {}

  static boolean contain(InetAddress address) {
    return address.isLoopbackAddress()
        || address.isAnyLocalAddress()
        || address.isLinkLocalAddress()
        || address.isSiteLocalAddress()
        || address.isMulticastAddress()
        || RESERVED.stream().anyMatch(range -> range.contains(address.getAddress()));
  }

  /** All addresses that start with the same bits. */
  private record Range(byte[] start, int bits) {

    static Range of(String start, int bits) {
      return new Range(InetAddress.ofLiteral(start).getAddress(), bits);
    }

    boolean contains(byte[] address) {
      if (address.length != start.length) {
        return false;
      }
      for (int bit = 0; bit < bits; bit++) {
        int mask = 0x80 >> (bit % 8);
        if ((address[bit / 8] & mask) != (start[bit / 8] & mask)) {
          return false;
        }
      }
      return true;
    }
  }
}
