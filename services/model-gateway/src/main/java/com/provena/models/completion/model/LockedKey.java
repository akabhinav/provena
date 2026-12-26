package com.provena.models.completion.model;

import java.time.Instant;

/** A customer's own key for a provider, as the database keeps it. */
public record LockedKey(String provider, byte[] locked, String ending, Instant addedAt) {}
