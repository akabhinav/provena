package com.provena.studio.release.model;

import com.provena.spec.RunMode;
import jakarta.validation.constraints.NotNull;

/** Moves the live version, changes the mode, or pauses the agent. */
public record ChangeDeployment(int liveVersion, @NotNull RunMode mode, boolean isPaused) {}
