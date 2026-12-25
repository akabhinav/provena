package com.provena.runtime.review.model;

import com.provena.contract.evaluation.MetricScore;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One run that waits for a look, with all that is needed to decide. */
public record ReviewItem(
    UUID runId,
    int version,
    Instant createdAt,
    ReviewReason reason,
    String input,
    @Nullable String answer,
    List<MetricScore> scores,
    List<PersonOpinion> thumbs) {}
