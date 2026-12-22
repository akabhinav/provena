package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.RunSetup;
import com.provena.runtime.run.model.RunStatus;
import com.provena.spec.SandboxNeeds;
import io.temporal.workflow.Workflow;
import java.math.BigDecimal;
import java.time.Duration;

/** Runs a customer's own agent in a sandbox. Its tools and models still go through our gateways. */
final class CustomRun {

  private static final Duration TIME_TO_START = Duration.ofMinutes(1);

  private final RunPlan plan;
  private final RunSetup setup;
  private final ToolDesk toolDesk;

  CustomRun(RunPlan plan, RunSetup setup, ToolDesk toolDesk) {
    this.plan = plan;
    this.setup = setup;
    this.toolDesk = toolDesk;
  }

  RunResult run() {
    SandboxNeeds needs = setup.bundle().spec().sandbox();
    Duration limit = Duration.ofSeconds(needs.seconds()).plus(TIME_TO_START);
    // One try only: we cannot know what a half-finished program has already done.
    WriteActivities sandbox =
        Workflow.newActivityStub(
            WriteActivities.class,
            Activities.options(Queues.WRITES, limit, 1, Duration.ofSeconds(1)));
    if (toolDesk.stopReason() != null) {
      return new RunResult(
          plan.runId(), RunStatus.STOPPED, null, toolDesk.stopReason(), 0, BigDecimal.ZERO);
    }
    return sandbox.runCustomAgent(plan);
  }
}
