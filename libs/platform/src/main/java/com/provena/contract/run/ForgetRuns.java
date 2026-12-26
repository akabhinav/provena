package com.provena.contract.run;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Runs that are deleted for good. */
public record ForgetRuns(@NotEmpty @Size(max = 1_000) List<UUID> runIds) {}
