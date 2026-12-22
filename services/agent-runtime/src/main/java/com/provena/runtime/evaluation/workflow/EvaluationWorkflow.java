package com.provena.runtime.evaluation.workflow;

import com.provena.runtime.evaluation.model.EvaluationPlan;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

/** Runs a version against its test cases. */
@WorkflowInterface
public interface EvaluationWorkflow {
  @WorkflowMethod
  void evaluate(EvaluationPlan plan);
}
