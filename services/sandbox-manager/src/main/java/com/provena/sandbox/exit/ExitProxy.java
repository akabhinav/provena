package com.provena.sandbox.exit;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.sandbox.job.model.SandboxSettings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * The only door out of a sandbox. It opens for the sites on the agent's list, and for nothing else.
 */
@Component
public class ExitProxy implements SmartLifecycle {

  private static final Logger log = LoggerFactory.getLogger(ExitProxy.class);
  private static final int LONGEST_HEAD = 16_384;
  private static final int QUIET_MILLIS = 60_000;

  private final SandboxSettings settings;
  private final ExitRights rights;
  private final OutsideAddressCheck addressCheck;
  private final ExecutorService connections = Executors.newVirtualThreadPerTaskExecutor();
  private volatile ServerSocket door;

  public ExitProxy(SandboxSettings settings, ExitRights rights, OutsideAddressCheck addressCheck) {
    this.settings = settings;
    this.rights = rights;
    this.addressCheck = addressCheck;
  }

  @Override
  public void start() {
    try {
      door = new ServerSocket(settings.proxyPort());
      connections.submit(this::acceptAll);
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private void acceptAll() {
    while (!door.isClosed()) {
      try {
        Socket sandbox = door.accept();
        connections.submit(() -> serve(sandbox));
      } catch (IOException closed) {
        log.debug("The exit proxy stopped listening");
      }
    }
  }

  private void serve(Socket sandbox) {
    try (sandbox) {
      sandbox.setSoTimeout(QUIET_MILLIS);
      ProxyRequest request = ProxyRequest.read(sandbox.getInputStream(), LONGEST_HEAD);
      boolean isGateway = rights.isGateway(request.authorization(), request.host(), request.port());
      if (isGateway) {
        connect(sandbox, request, InetAddress.getByName(request.host()));
        return;
      }
      if (!rights.mayReach(request.authorization(), request.host())) {
        answer(
            sandbox,
            request.authorization() == null
                ? "407 Proxy Authentication Required"
                : "403 Forbidden");
        return;
      }
      openSite(sandbox, request);
    } catch (InvalidRequestException refused) {
      log.warn("A sandbox asked for a private address");
    } catch (IOException ended) {
      log.debug("A connection of a sandbox ended", ended);
    }
  }

  private void openSite(Socket sandbox, ProxyRequest request) throws IOException {
    boolean isOurs = addressCheck.isTrusted(request.addressToCheck());
    if (!isOurs && !request.isWebPort()) {
      answer(sandbox, "403 Forbidden");
      return;
    }
    // A site on the list can still point to a private address. The name is looked up only once,
    // so it cannot point somewhere else after the check.
    connect(sandbox, request, addressCheck.findOutside(request.addressToCheck()));
  }

  private void connect(Socket sandbox, ProxyRequest request, InetAddress machine)
      throws IOException {
    try (Socket site = new Socket(machine, request.port())) {
      site.setSoTimeout(QUIET_MILLIS);
      if (request.isTunnel()) {
        answer(sandbox, "200 Connection Established");
      } else {
        site.getOutputStream().write(request.headForSite());
      }
      passOn(sandbox, site);
    }
  }

  private void passOn(Socket sandbox, Socket site) throws IOException {
    Future<?> upwards =
        connections.submit(() -> {
          sandbox.getInputStream().transferTo(site.getOutputStream());
          site.shutdownOutput();
          return null;
        });
    site.getInputStream().transferTo(sandbox.getOutputStream());
    upwards.cancel(true);
  }

  private void answer(Socket sandbox, String status) throws IOException {
    String challenge =
        status.startsWith("407") ? "Proxy-Authenticate: Basic realm=\"sandbox\"\r\n" : "";
    String text = "HTTP/1.1 " + status + "\r\n" + challenge + "\r\n";
    sandbox.getOutputStream().write(text.getBytes(StandardCharsets.US_ASCII));
  }

  @Override
  public void stop() {
    try {
      door.close();
    } catch (IOException failure) {
      log.warn("The exit proxy did not close cleanly", failure);
    }
    connections.shutdownNow();
  }

  @Override
  public boolean isRunning() {
    return door != null && !door.isClosed();
  }
}
