package com.provena.runtime.run.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One message in a talk and what the agent answered. */
public record TalkTurn(UUID runId, String input, @Nullable String answer) {}
