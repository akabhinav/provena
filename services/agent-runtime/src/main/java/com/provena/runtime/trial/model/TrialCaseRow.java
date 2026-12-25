package com.provena.runtime.trial.model;

import com.provena.platform.storage.ContentRef;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** One old case as it is saved. Its run holds the work of the agent. */
public record TrialCaseRow(
    UUID trialId,
    UUID runId,
    int position,
    ContentRef peopleDid,
    @Nullable Verdict verdict,
    @Nullable String reason,
    @Nullable String decidedBy) {}
