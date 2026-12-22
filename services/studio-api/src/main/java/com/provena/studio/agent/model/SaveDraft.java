package com.provena.studio.agent.model;

import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

/** New content for a draft. The revision is the one that the person started from. */
public record SaveDraft(int revision, @NotNull JsonNode spec) {}
