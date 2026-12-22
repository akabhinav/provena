package com.provena.runtime.approval.model;

import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.model.ToolStep;

/** An action that needs a person before it can go on. */
public record AskPerson(RunPlan plan, ToolAsk ask, ToolStep step) {}
