package com.provena.studio.pipeline.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Asks for a key. The name says where it is used. */
public record NewKey(@NotBlank @Size(max = 80) String name) {}
