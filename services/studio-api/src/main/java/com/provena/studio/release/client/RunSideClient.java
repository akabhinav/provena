package com.provena.studio.release.client;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.contract.run.StartedTry;
import com.provena.contract.run.SuggestionStats;
import com.provena.contract.run.TryRequest;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import com.provena.release.model.ReleaseMessage;
import com.provena.studio.release.model.ReleaseTask;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Talks to the two services that run agents. */
@Component
public class RunSideClient {

  private final InternalClient runtime;
  private final InternalClient toolGateway;

  public RunSideClient(
      InternalHttp http,
      @Value("${provena.runtime-url}") String runtimeAddress,
      @Value("${provena.tool-gateway-url}") String toolGatewayAddress) {
    this.runtime = http.to("agent-runtime", runtimeAddress, Duration.ofSeconds(15));
    this.toolGateway = http.to("tool-gateway", toolGatewayAddress, Duration.ofSeconds(15));
  }

  public void send(Caller caller, ReleaseTask.Target target, ReleaseMessage message) {
    InternalClient service = target == ReleaseTask.Target.RUNTIME ? runtime : toolGateway;
    service.post(caller, "/internal/releases", message, Void.class);
  }

  public StartedTry startTry(Caller caller, TryRequest request) {
    return runtime.post(caller, "/internal/draft-runs", request, StartedTry.class);
  }

  public void startEvaluation(Caller caller, EvaluationRequest request) {
    runtime.post(caller, "/internal/evaluations", request, Void.class);
  }

  public EvaluationReport readReport(Caller caller, UUID evaluationId) {
    return runtime.get(caller, "/internal/evaluations/" + evaluationId, EvaluationReport.class);
  }

  public List<SuggestionStats> countSuggestions(Caller caller, UUID agentId) {
    return List.of(
        runtime.get(
            caller, "/internal/agents/" + agentId + "/suggestions", SuggestionStats[].class));
  }
}
