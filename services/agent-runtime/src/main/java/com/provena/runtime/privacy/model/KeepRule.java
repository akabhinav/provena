package com.provena.runtime.privacy.model;

import java.util.UUID;

/** Runs of this company that are older are deleted. */
public record KeepRule(UUID tenantId, int keepDays) {}
