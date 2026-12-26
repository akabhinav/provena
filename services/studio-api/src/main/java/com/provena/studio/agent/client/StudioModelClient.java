package com.provena.studio.agent.client;

import com.provena.contract.completion.ChatMessage;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.Payer;
import com.provena.contract.completion.ToolOffer;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import com.provena.spec.ModelTier;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Asks a model on behalf of a person in the studio. */
@Component
public class StudioModelClient {

  private final InternalClient gateway;

  public StudioModelClient(
      InternalHttp http, @Value("${provena.model-gateway-url}") String address) {
    this.gateway = http.to("model-gateway", address, Duration.ofMinutes(2));
  }

  public CompletionResponse ask(Caller caller, List<ChatMessage> messages, ToolOffer tool) {
    return ask(caller, messages, List.of(tool));
  }

  public CompletionResponse ask(Caller caller, List<ChatMessage> messages, List<ToolOffer> tools) {
    CompletionRequest request =
        new CompletionRequest(
            new Payer(null, null, null, null),
            CompletionRequest.Purpose.STUDIO,
            ModelTier.DEEP,
            ModelTier.BALANCED,
            messages,
            tools,
            null,
            8_000,
            "INR",
            0);
    return gateway.post(caller, "/internal/completions", request, CompletionResponse.class);
  }
}
