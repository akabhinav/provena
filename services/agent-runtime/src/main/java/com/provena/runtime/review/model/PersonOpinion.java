package com.provena.runtime.review.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** An opinion with the person who gave it. */
public record PersonOpinion(
    String userId, String name, boolean isGood, @Nullable String comment, Instant createdAt) {}
