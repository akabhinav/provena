package com.provena.runtime.run.model;

/** A master agent hands a part of its task to a team member. */
public record TeamAsk(ToolAsk ask, RunBudget budget) {}
