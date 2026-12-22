package com.provena.contract.evaluation;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.UUID;

/** Asks the runtime to run a version against its test cases. */
public record EvaluationRequest(
    @NotNull UUID evaluationId,
    @NotNull UUID agentId,
    int version,
    @Positive int runsPerCase,
    @NotEmpty List<TestCase> cases) {}
