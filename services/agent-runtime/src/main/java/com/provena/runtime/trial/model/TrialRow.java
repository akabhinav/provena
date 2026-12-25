package com.provena.runtime.trial.model;

import java.time.Instant;
import java.util.UUID;

/** One trial as it is saved. */
public record TrialRow(
    UUID trialId, UUID agentId, int version, String name, String startedBy, Instant createdAt) {}
