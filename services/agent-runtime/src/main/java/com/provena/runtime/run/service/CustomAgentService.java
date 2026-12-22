package com.provena.runtime.run.service;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.security.InternalTokens;
import com.provena.platform.security.SandboxRun;
import com.provena.platform.storage.ContentRef;
import com.provena.runtime.run.client.SandboxClient;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunStatus;
import com.provena.runtime.run.model.StepRow;
import com.provena.runtime.run.model.StepSummary;
import com.provena.spec.SandboxNeeds;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Runs a customer's own container. It gets a short-lived token instead of any real secret. */
@Service
public class CustomAgentService {

  private static final Duration EXTRA_TIME = Duration.ofMinutes(1);

  private final FindAgentService findAgentService;
  private final RunContentService contentService;
  private final RecordStepService recordStepService;
  private final SandboxClient sandboxClient;
  private final InternalTokens internalTokens;

  public CustomAgentService(
      FindAgentService findAgentService,
      RunContentService contentService,
      RecordStepService recordStepService,
      SandboxClient sandboxClient,
      InternalTokens internalTokens) {
    this.findAgentService = findAgentService;
    this.contentService = contentService;
    this.recordStepService = recordStepService;
    this.sandboxClient = sandboxClient;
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
            0,
            BigDecimal.ZERO,
            time.toMillis()));
    return isGood
        ? new RunResult(plan.runId(), RunStatus.FINISHED, output, null, 0, BigDecimal.ZERO)
        : new RunResult(
            plan.runId(),
            RunStatus.FAILED,
            null,
            "The custom agent failed: " + result.reason(),
            0,
            BigDecimal.ZERO);
  }
}
