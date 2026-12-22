package com.provena.studio.release.model;

import java.util.UUID;

/** An evaluation whose result we still wait for. */
public record RunningEvaluation(UUID evaluationId, UUID tenantId, UUID agentId, int version) {}
