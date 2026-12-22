package com.provena.contract.run;

import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** What went into a run and what the tools said, so that a real run can become a test case. */
public record RunRecord(
    UUID agentId,
    int version,
    String input,
    Map<String, Object> toolAnswers,
    @Nullable String answer) {}
