package com.provena.tools.call.client;

import com.provena.contract.approval.UseApproval;
import com.provena.contract.approval.UsedApproval;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Asks the runtime whether a person really approved this exact action. */
@Component
public class ApprovalClient {

  private final InternalClient runtime;

  public ApprovalClient(InternalHttp http, @Value("${provena.runtime-url}") String address) {
    this.runtime = http.to("agent-runtime", address, Duration.ofSeconds(10));
  }

  public UsedApproval use(Caller caller, UUID approvalId, UseApproval request) {
    return runtime.post(
        caller, "/internal/approvals/" + approvalId + "/use", request, UsedApproval.class);
  }
}
