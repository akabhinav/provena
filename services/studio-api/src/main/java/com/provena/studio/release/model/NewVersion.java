package com.provena.studio.release.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Freezes the draft and tests it. The note tells colleagues what changed. */
public record NewVersion(int revision, @NotBlank @Size(max = 500) String note) {}
