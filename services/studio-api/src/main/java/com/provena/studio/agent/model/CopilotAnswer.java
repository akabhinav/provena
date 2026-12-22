package com.provena.studio.agent.model;

import com.provena.spec.SpecChange;
import com.provena.spec.design.DesignProblem;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** The copilot's proposal. Nothing changes until the person accepts it. */
public record CopilotAnswer(
    String reply,
    List<SpecChange> changes,
    @Nullable JsonNode proposal,
    List<DesignProblem> problems) {}
