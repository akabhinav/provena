package com.provena.runtime.review.model;

import java.util.UUID;

/** A run that waits for a look, before its texts are read. */
public record WaitingRun(UUID runId, ReviewReason reason) {}
