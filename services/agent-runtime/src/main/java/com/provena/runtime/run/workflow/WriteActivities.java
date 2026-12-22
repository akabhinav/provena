package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.RunResult;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import io.temporal.activity.ActivityInterface;

/** Changes something in a business app, or runs a custom agent that may do so. */
@ActivityInterface
public interface WriteActivities {
  ToolStep useTool(ToolAsk ask);

  RunResult runCustomAgent(RunPlan plan);
}
