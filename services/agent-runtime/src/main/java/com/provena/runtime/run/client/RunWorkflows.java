package com.provena.runtime.run.client;

import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.workflow.AgentRunWorkflow;
import com.provena.runtime.run.workflow.Queues;
import io.temporal.api.enums.v1.WorkflowExecutionStatus;
import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowNotFoundException;
import io.temporal.client.WorkflowOptions;
import io.temporal.common.Priority;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/** Starts and signals run workflows in Temporal. */
@Component
public class RunWorkflows {

  private final WorkflowClient temporal;

  public RunWorkflows(WorkflowClient temporal) {
    this.temporal = temporal;
  }

  /** The run ID is the workflow ID, so starting the same run twice does nothing. */
  public void start(RunPlan plan) {
    WorkflowOptions options =
        WorkflowOptions.newBuilder()
            .setWorkflowId(plan.runId().toString())
            .setTaskQueue(Queues.RUNS)
            .setWorkflowIdReusePolicy(
                WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
            // Tenants take turns inside each queue, so a busy one cannot hold up the others.
            .setPriority(Priority.newBuilder().setFairnessKey(plan.tenantId().toString()).build())
            .build();
    try {
      WorkflowClient.start(temporal.newWorkflowStub(AgentRunWorkflow.class, options)::run, plan);
    } catch (WorkflowExecutionAlreadyStarted alreadyStarted) {
      // Another worker was faster. The run is on its way, and that is all we want.
    }
  }

  public void decide(UUID runId, PersonDecision decision) {
    signal(runId, run -> run.decide(decision));
  }

  public void stop(UUID runId, String reason) {
    signal(runId, run -> run.stop(reason));
  }

  /** True if Temporal no longer works on this run, for example because an operator ended it. */
  public boolean isGone(UUID runId) {
    try {
      WorkflowExecutionStatus status =
          temporal.newUntypedWorkflowStub(runId.toString()).describe().getStatus();
      return status != WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_RUNNING
          && status != WorkflowExecutionStatus.WORKFLOW_EXECUTION_STATUS_CONTINUED_AS_NEW;
    } catch (WorkflowNotFoundException missing) {
      return true;
    }
  }

  private void signal(UUID runId, Consumer<AgentRunWorkflow> message) {
    try {
      message.accept(temporal.newWorkflowStub(AgentRunWorkflow.class, runId.toString()));
    } catch (WorkflowNotFoundException alreadyOver) {
      // The run has ended, so nobody is waiting for this message.
    }
  }
}
