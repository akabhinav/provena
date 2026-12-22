package com.provena.runtime.run.model;

import java.util.UUID;

/** The run that belongs to a request. A repeated request gives the same run. */
public record StartedRun(UUID runId, boolean isNew) {}
