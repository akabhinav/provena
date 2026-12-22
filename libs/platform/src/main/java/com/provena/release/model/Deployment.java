package com.provena.release.model;

import com.provena.spec.RunMode;
import java.util.UUID;

/** Which version of an agent is live, and in which mode. Rollback only moves this pointer. */
public record Deployment(UUID agentId, int liveVersion, RunMode mode, boolean isPaused) {}
