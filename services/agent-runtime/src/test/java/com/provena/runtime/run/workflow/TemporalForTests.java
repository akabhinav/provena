package com.provena.runtime.run.workflow;

import com.provena.platform.secret.SecretBox;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.temporal.TemporalConfig;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.client.WorkflowOptions;
import io.temporal.common.WorkflowExecutionHistory;
import io.temporal.testing.TestEnvironmentOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.testing.WorkflowReplayer;
import io.temporal.worker.Worker;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** Temporal's test server with our workflow on it, and with scripted steps instead of real ones. */
class TemporalForTests implements AutoCloseable {

  private static final SecretBox BOX =
      new SecretBox("MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=");

  private final ScriptedSteps steps;
  private final TestWorkflowEnvironment server;
  private Worker runs;

  TemporalForTests(ScriptedSteps steps) {
    this.steps = steps;
    WorkflowClientOptions client =
        WorkflowClientOptions.newBuilder()
            .setDataConverter(TemporalConfig.dataConverter(BOX))
            .build();
    server =
        TestWorkflowEnvironment.newInstance(
            TestEnvironmentOptions.newBuilder().setWorkflowClientOptions(client).build());
    for (String queue :
        List.of(Queues.RUNS, Queues.MODELS, Queues.READS, Queues.WRITES, Queues.SEARCH)) {
      Worker worker = server.newWorker(queue);
      worker.registerActivitiesImplementations(steps);
      if (Queues.RUNS.equals(queue)) {
        worker.registerWorkflowImplementationTypes(AgentRunWorkflowImpl.class);
        runs = worker;
      }
    }
    server.start();
  }

  /** Gives the workflow of a run. A decision of the scripted person goes to the same one. */
  AgentRunWorkflow start(RunPlan plan) {
    String runId = plan.runId().toString();
    WorkflowOptions options =
        WorkflowOptions.newBuilder().setTaskQueue(Queues.RUNS).setWorkflowId(runId).build();
    steps.tellRun =
        decision ->
            server
                .getWorkflowClient()
                .newWorkflowStub(AgentRunWorkflow.class, runId)
                .decide(decision);
    return server.getWorkflowClient().newWorkflowStub(AgentRunWorkflow.class, options);
  }

  /** Does something after a while on the clock of the test server, which jumps ahead. */
  void later(Duration wait, Runnable action) {
    server.registerDelayedCallback(wait, action);
  }

  String historyOf(UUID runId) {
    return server.getWorkflowClient().fetchHistory(runId.toString()).toJson(true);
  }

  /** Lets today's code go through a run of the past. It fails if the code would do other steps. */
  void replay(String history) throws Exception {
    WorkflowReplayer.replayWorkflowExecution(WorkflowExecutionHistory.fromJson(history), runs);
  }

  @Override
  public void close() {
    server.close();
  }
}
