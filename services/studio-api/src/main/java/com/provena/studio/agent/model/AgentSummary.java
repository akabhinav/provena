package com.provena.studio.agent.model;

import com.provena.spec.RunMode;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One line in the list of agents. */
public record AgentSummary(
    UUID agentId,
    String shortName,
    String name,
    String type,
    Instant updatedAt,
    @Nullable Integer liveVersion,
    @Nullable RunMode mode,
    boolean isPaused) {}
