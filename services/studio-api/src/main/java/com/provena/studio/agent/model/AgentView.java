package com.provena.studio.agent.model;

import com.provena.release.model.Deployment;
import com.provena.spec.design.DesignProblem;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** An agent as the builder shows it, with everything that is still wrong. */
public record AgentView(
    UUID agentId,
    int revision,
    JsonNode draft,
    List<DesignProblem> problems,
    @Nullable Deployment deployment,
    Instant updatedAt) {}
