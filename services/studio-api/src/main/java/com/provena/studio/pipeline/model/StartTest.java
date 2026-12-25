package com.provena.studio.pipeline.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * Asks for a test.
 *
 * @param spec the design to test, or nothing for the draft in the studio
 */
public record StartTest(@NotBlank @Size(max = 500) String note, @Nullable JsonNode spec) {}
