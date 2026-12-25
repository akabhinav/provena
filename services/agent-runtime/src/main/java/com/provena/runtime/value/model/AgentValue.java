package com.provena.runtime.value.model;

import org.jspecify.annotations.Nullable;

/** The work of one agent and what it saved. Without numbers from people, nothing is guessed. */
public record AgentValue(WorkDone work, @Nullable WorkByHand byHand, @Nullable Saved saved) {}
