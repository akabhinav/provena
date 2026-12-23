package com.provena.runtime.run.service;

import com.provena.contract.completion.RunUsage;
import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.error.RemoteCallException;
import com.provena.platform.security.InternalTokens;
import com.provena.platform.security.SandboxRun;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.client.ModelGatewayClient;
import com.provena.runtime.run.client.SandboxClient;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.spec.SandboxNeeds;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Runs a customer's own container. It gets a short-lived token instead of any real secret. */
@Service
public class CustomAgentService {

  private static final Logger log = LoggerFactory.getLogger(CustomAgentService.class);
  private static final Duration EXTRA_TIME = Duration.ofMinutes(1);

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final SandboxClient sandboxClient;
  private final ModelGatewayClient modelGatewayClient;
  private final InternalTokens internalTokens;

  public CustomAgentService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      SandboxClient sandboxClient,
      ModelGatewayClient modelGatewayClient,
      InternalTokens internalTokens) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.sandboxClient = sandboxClient;
    this.modelGatewayClient = modelGatewayClient;
    this.internalTokens = internalTokens;
  }

  public RunResult run(RunPlan plan) {
    SandboxNeeds needs = findAgentService.bundleOf(plan).spec().sandbox();
    SandboxRun rights =
        new SandboxRun(
            plan.runId(),
            plan.agentId(),
            plan.version(),
            plan.mode(),
            plan.budget().tokens(),
            plan.budget().cost(),
            plan.budget().currency(),
            plan.parent() == null ? null : plan.parent().agentId(),
            plan.parent() == null ? null : plan.parent().version());
    Duration lifetime = Duration.ofSeconds(needs.seconds()).plus(EXTRA_TIME);
    SandboxJob job =
        new SandboxJob(
            plan.runId().toString(),
            SandboxJob.Kind.CUSTOM,
            Map.of("input", contentService.load(plan.tenantId(), plan.input())),
            needs,
            internalTokens.issueForSandbox(plan.caller(), rights, lifetime));
    Instant started = Instant.now();
    SandboxResult result = sandboxClient.run(plan.caller(), job);
    return save(plan, needs, result, Duration.between(started, Instant.now()));
  }

  private RunResult save(RunPlan plan, SandboxNeeds needs, SandboxResult result, Duration time) {
    boolean isGood = result.isFinished() && result.exitCode() == 0 && result.output() != null;
    String said = isGood ? result.output() : result.reason() + "\n" + result.errors();
    // We cannot see what the container has read, so its words count as text from outside.
    ContentRef output = contentService.saveText(plan, "custom-output", said).asOutsideText();
    RunUsage usage = usageOf(plan);
    recordStepService.record(
        plan.tenantId(),
        new StepRow(
            plan.runId(),
            "custom",
            StepSummary.StepKind.CUSTOM,
            String.valueOf(needs.image()),
            isGood ? "finished" : "failed",
            plan.input(),
            output,
            usage.tokens(),
            usage.cost(),
            time.toMillis()));
    return isGood
        ? new RunResult(
            plan.runId(), RunStatus.FINISHED, output, null, usage.tokens(), usage.cost())
        : new RunResult(
            plan.runId(),
            RunStatus.FAILED,
            null,
            "The custom agent failed: " + result.reason(),
            usage.tokens(),
            usage.cost());
  }

  /**
   * The program calls models itself, so only the model gateway knows what the run used. The work is
   * already done, so a missing number must not fail the run and start the program again.
   */
  private RunUsage usageOf(RunPlan plan) {
    try {
      return modelGatewayClient.usageOf(plan.caller(), plan.runId());
    } catch (RemoteCallException failure) {
      log.warn("The usage of custom run {} is missing", plan.runId(), failure);
      return RunUsage.NOTHING;
    }
  }
}
