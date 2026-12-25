package com.provena.runtime.approval.model;

import java.time.Instant;

/** A card and the time when a person decided it, for a report. */
public record DecidedApproval(Approval approval, Instant decidedAt) {}
