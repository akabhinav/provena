package com.provena.studio.agent.model;

import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** An agent that is being built. The draft may still have mistakes. */
public record Agent(
    UUID agentId,
    String shortName,
    JsonNode draft,
    int revision,
    String createdBy,
    Instant updatedAt) {}
