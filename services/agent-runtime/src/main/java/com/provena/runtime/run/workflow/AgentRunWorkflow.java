package com.provena.runtime.run.workflow;

import com.provena.runtime.approval.model.PersonDecision;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

/** One run of an agent. It survives crashes, because Temporal remembers every finished step. */
@WorkflowInterface
public interface AgentRunWorkflow {

  @WorkflowMethod
  RunResult run(RunPlan plan);

  /** A person decided about an action. */
  @SignalMethod
  void decide(PersonDecision decision);

  /** A person, or the kill switch, ends the run. */
  @SignalMethod
  void stop(String reason);
}
