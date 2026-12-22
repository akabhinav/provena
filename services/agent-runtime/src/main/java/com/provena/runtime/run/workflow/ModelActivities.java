package com.provena.runtime.run.workflow;

import com.provena.runtime.run.model.ModelAsk;
import com.provena.runtime.run.model.ModelStep;
import io.temporal.activity.ActivityInterface;

/** Asks a model what to do next. */
@ActivityInterface
public interface ModelActivities {
  ModelStep askModel(ModelAsk ask);
}
