package com.provena.runtime.trial.model;

import jakarta.validation.constraints.NotNull;

/** The view of a person on one case. It counts more than the one of the judge. */
public record DecideCase(@NotNull Verdict verdict) {}
