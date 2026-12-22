package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;
import io.temporal.activity.ActivityInterface;

/** Searches the company's knowledge. */
@ActivityInterface
public interface SearchActivities {
  ToolStep searchKnowledge(ToolAsk ask);
}
