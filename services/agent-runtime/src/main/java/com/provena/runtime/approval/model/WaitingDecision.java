package com.provena.runtime.approval.model;

import java.util.UUID;

/** A decision that its run has not heard about yet. */
public record WaitingDecision(UUID approvalId, UUID tenantId, UUID runId) {}
