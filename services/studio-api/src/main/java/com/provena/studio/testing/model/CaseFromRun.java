package com.provena.studio.testing.model;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Asks for a test case that is made from a real run. */
public record CaseFromRun(@NotNull UUID runId) {}
