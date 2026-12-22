package com.provena.studio.testing.client;

import com.provena.contract.run.RunRecord;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Reads what happened in a real run. */
@Component
public class RunRecordClient {

  private final InternalClient runtime;

  public RunRecordClient(InternalHttp http, @Value("${provena.runtime-url}") String address) {
    this.runtime = http.to("agent-runtime", address, Duration.ofSeconds(15));
  }

  public RunRecord read(Caller caller, UUID runId) {
    return runtime.get(caller, "/v1/runs/" + runId + "/record", RunRecord.class);
  }
}
