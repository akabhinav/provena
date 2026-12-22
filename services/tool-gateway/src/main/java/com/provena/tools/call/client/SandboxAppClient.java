package com.provena.tools.call.client;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.spec.SandboxNeeds;
import com.provena.tools.call.client.AppLookup.Answer;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Sends code and browser work to the sandbox servers. */
@Component
public class SandboxAppClient implements AppClient {

  private static final Duration LONGEST_JOB = Duration.ofMinutes(16);

  private final InternalClient sandboxes;

  public SandboxAppClient(InternalHttp http, @Value("${provena.sandbox-url}") String address) {
    this.sandboxes = http.to("sandbox-manager", address, LONGEST_JOB);
  }

  @Override
  public Connection.Kind kind() {
    return Connection.Kind.SANDBOX;
  }

  @Override
  public AppResult send(Connection connection, PreparedCall call) {
    boolean isCode = "code.run".equals(call.tool().route().remoteName());
    SandboxNeeds needs =
        call.needs() == null ? new SandboxNeeds(null, null, null, null) : call.needs();
    SandboxJob job =
        new SandboxJob(
            call.request().callId(),
            isCode ? SandboxJob.Kind.CODE : SandboxJob.Kind.BROWSER,
            call.request().arguments(),
            needs,
            null);
    SandboxResult result =
        sandboxes.post(call.caller(), "/internal/sandboxes", job, SandboxResult.class);
    return result.isFinished() && result.exitCode() == 0
        ? AppResult.done(Map.of("output", result.output()))
        : AppResult.refused(result.reason() + "\n" + result.errors());
  }

  @Override
  public AppLookup lookUp(Connection connection, PreparedCall call) {
    return AppLookup.of(Answer.CANNOT_TELL);
  }
}
