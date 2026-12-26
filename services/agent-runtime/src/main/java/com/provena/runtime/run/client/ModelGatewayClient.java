package com.provena.runtime.run.client;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.MoneyWarning;
import com.provena.contract.completion.RunUsage;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Asks the model gateway for an answer. */
@Component
public class ModelGatewayClient {

  private final InternalClient gateway;

  public ModelGatewayClient(
      InternalHttp http, @Value("${provena.model-gateway-url}") String address) {
    this.gateway = http.to("model-gateway", address, Duration.ofSeconds(115));
  }

  public CompletionResponse complete(Caller caller, CompletionRequest request) {
    return gateway.post(caller, "/internal/completions", request, CompletionResponse.class);
  }

  /** For all companies. The gateway hands out each warning only once. */
  public List<MoneyWarning> takeMoneyWarnings() {
    Caller nobody = Caller.service(new UUID(0, 0), "agent-runtime");
    return List.of(
        gateway.post(nobody, "/internal/money-warnings", Map.of(), MoneyWarning[].class));
  }

  /** What a run has used so far, also when its own program asked for the answers. */
  public RunUsage usageOf(Caller caller, UUID runId) {
    return gateway.get(caller, "/internal/usage/runs/" + runId, RunUsage.class);
  }
}
