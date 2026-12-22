package com.provena.runtime.run.client;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Runs a customer's own agent in an isolated machine. */
@Component
public class SandboxClient {

  private final InternalClient sandboxes;

  public SandboxClient(InternalHttp http, @Value("${provena.sandbox-url}") String address) {
    this.sandboxes = http.to("sandbox-manager", address, Duration.ofMinutes(16));
  }

  public SandboxResult run(Caller caller, SandboxJob job) {
    return sandboxes.post(caller, "/internal/sandboxes", job, SandboxResult.class);
  }
}
