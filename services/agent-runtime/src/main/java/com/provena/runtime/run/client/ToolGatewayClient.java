package com.provena.runtime.run.client;

import com.provena.contract.tool.ToolCallRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Asks the tool gateway to do something in a business app. */
@Component
public class ToolGatewayClient {

  private final InternalClient gateway;

  public ToolGatewayClient(
      InternalHttp http, @Value("${provena.tool-gateway-url}") String address) {
    this.gateway = http.to("tool-gateway", address, Duration.ofMinutes(16));
  }

  public ToolOutcome call(Caller caller, ToolCallRequest request) {
    return gateway.post(caller, "/internal/tool-calls", request, ToolOutcome.class);
  }
}
