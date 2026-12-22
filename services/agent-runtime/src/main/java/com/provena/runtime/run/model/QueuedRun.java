package com.provena.runtime.run.model;

import java.util.UUID;

/** A run in the queue. It holds only IDs. */
public record QueuedRun(UUID tenantId, UUID runId) {}
