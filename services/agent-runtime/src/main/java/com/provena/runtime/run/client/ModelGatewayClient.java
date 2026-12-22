package com.provena.runtime.run.client;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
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
}
