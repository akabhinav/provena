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
    if (!isTrusted(address)) {
      resolveOutside(address);
    }
  }

  /** The checked machine itself. Connect to it, so that the name cannot change its meaning. */
  public InetAddress findOutside(URI address) {
    return isTrusted(address) ? resolve(address.getHost())[0] : resolveOutside(address)[0];
  }

  /** Our own hosts that may be called, such as the gateways. They stand in the settings. */
  public boolean isTrusted(URI address) {
    String host = address.getHost();
    boolean isWeb = "https".equals(address.getScheme()) || "http".equals(address.getScheme());
    if (host == null || !isWeb) {
      throw new InvalidRequestException("Use a full web address, such as https://api.example.com");
    }
    return trustedHosts.contains(host);
  }

  private InetAddress[] resolveOutside(URI address) {
    if (!"https".equals(address.getScheme())) {
      throw new InvalidRequestException("The address must start with https");
    }
    InetAddress[] found = resolve(address.getHost());
    if (Arrays.stream(found).anyMatch(InsideRanges::contain)) {
      throw new InvalidRequestException("This address points to a private network");
    }
    return found;
  }

  private InetAddress[] resolve(String host) {
    try {
      return InetAddress.getAllByName(host);
    } catch (UnknownHostException error) {
      throw new InvalidRequestException("The host " + host + " cannot be found");
    }
  }
}
