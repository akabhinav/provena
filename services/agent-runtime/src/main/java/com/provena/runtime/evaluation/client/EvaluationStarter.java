package com.provena.runtime.evaluation.client;

import com.provena.runtime.evaluation.model.EvaluationPlan;
import com.provena.runtime.evaluation.workflow.EvaluationWorkflow;
import com.provena.runtime.run.workflow.Queues;
import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
import io.temporal.common.Priority;
import org.springframework.stereotype.Component;

/** Starts evaluations in Temporal. */
@Component
public class EvaluationStarter {

  private final WorkflowClient temporal;

  public EvaluationStarter(WorkflowClient temporal) {
    this.temporal = temporal;
  }

  public void start(EvaluationPlan plan) {
    WorkflowOptions options =
        WorkflowOptions.newBuilder()
            .setWorkflowId("evaluation-" + plan.evaluationId())
            .setTaskQueue(Queues.TESTS)
            .setWorkflowIdReusePolicy(
                WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_REJECT_DUPLICATE)
            .setPriority(
                Priority.newBuilder().setFairnessKey(plan.caller().tenantId().toString()).build())
            .build();
    try {
      WorkflowClient.start(
          temporal.newWorkflowStub(EvaluationWorkflow.class, options)::evaluate, plan);
    } catch (WorkflowExecutionAlreadyStarted alreadyStarted) {
      // The studio asked twice for the same evaluation. One is enough.
    }
  }
}
