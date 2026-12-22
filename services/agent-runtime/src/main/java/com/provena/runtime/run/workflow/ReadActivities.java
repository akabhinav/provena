package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import io.temporal.activity.ActivityInterface;

/** Reads from business apps. */
@ActivityInterface
public interface ReadActivities {
  ToolStep readTool(ToolAsk ask);
}
