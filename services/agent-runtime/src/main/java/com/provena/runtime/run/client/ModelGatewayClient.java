package com.provena.runtime.run.client;

import com.provena.contract.completion.AnswerPiece;
import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.contract.completion.MoneyWarning;
import com.provena.contract.completion.RunUsage;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import com.provena.spec.SpecJson;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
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

  /** The same answer, but the listener hears its text while the model still writes. */
  public CompletionResponse complete(
      Caller caller, CompletionRequest request, DraftListener listener) {
    AtomicReference<CompletionResponse> whole = new AtomicReference<>();
    gateway.postForLines(
        caller,
        "/internal/completions/stream",
        request,
        line -> {
          AnswerPiece piece = SpecJson.read(line, AnswerPiece.class);
          if (piece.failure() != null) {
            AnswerPiece.Failure failure = piece.failure();
            throw new RemoteCallException(
                HttpStatus.valueOf(failure.status()), failure.code(), failure.message(), 0);
          }
          if (piece.text() != null) {
            listener.onText(piece.text());
          } else if (piece.whole() == null) {
            listener.onStartAgain();
          }
          whole.set(piece.whole());
        });
    if (whole.get() == null) {
      throw new RemoteCallException(
          HttpStatus.BAD_GATEWAY, "broken_off", "The answer broke off half way", 0);
    }
    return whole.get();
  }

  /** Hears an answer before it is whole. */
  public interface DraftListener {
    void onText(String piece);

    void onStartAgain();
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
