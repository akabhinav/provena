package com.provena.runtime.run.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** One run with its input, its steps and its answer. */
public record RunDetails(
    RunSummary run,
    String input,
    @Nullable String answer,
    List<StepSummary> steps,
    List<RunSummary> teamRuns) {}
