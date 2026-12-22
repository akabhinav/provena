package com.provena.studio.agent.model;

import com.provena.spec.AgentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** How a person starts a new agent: from nothing, or from a template. */
public record NewAgent(
    @NotBlank @Size(max = 80) String name, @Nullable AgentType type, @Nullable String templateId) {}
