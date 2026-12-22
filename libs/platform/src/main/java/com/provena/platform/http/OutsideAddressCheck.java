package com.provena.platform.http;

import com.provena.platform.error.InvalidRequestException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Stops a customer's address from pointing back into our own network. */
@Component
public class OutsideAddressCheck {

  private final Set<String> trustedHosts;

  public OutsideAddressCheck(@Value("${provena.trusted-hosts:}") List<String> trustedHosts) {
    this.trustedHosts = Set.copyOf(trustedHosts);
  }

  public void requireOutside(URI address) {
    String host = address.getHost();
    boolean isWeb = "https".equals(address.getScheme()) || "http".equals(address.getScheme());
    if (host == null || !isWeb) {
      throw new InvalidRequestException("Use a full web address, such as https://api.example.com");
    }
    if (trustedHosts.contains(host)) {
      return;
    }
    if (!"https".equals(address.getScheme())) {
      throw new InvalidRequestException("The address must start with https");
    }
    if (Arrays.stream(resolve(host)).anyMatch(this::isInside)) {
      throw new InvalidRequestException("This address points to a private network");
    }
  }

  private InetAddress[] resolve(String host) {
    try {
      return InetAddress.getAllByName(host);
    } catch (UnknownHostException error) {
      throw new InvalidRequestException("The host " + host + " cannot be found");
    }
  }

  private boolean isInside(InetAddress address) {
    byte first = address.getAddress()[0];
    byte second = address.getAddress()[1];
    boolean isUniqueLocalV6 = address.getAddress().length == 16 && (first & 0xfe) == 0xfc;
    boolean isCarrierRange =
        address.getAddress().length == 4 && first == 100 && (second & 0xc0) == 64;
    return address.isLoopbackAddress()
        || address.isAnyLocalAddress()
        || address.isLinkLocalAddress()
        || address.isSiteLocalAddress()
        || address.isMulticastAddress()
        || isUniqueLocalV6
        || isCarrierRange;
  }
}
