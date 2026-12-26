package com.provena.studio.agent.model;

import com.provena.contract.evaluation.TestCase;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** A plan that a person agreed to. The tests are the ones that they read and kept. */
public record PlannedAgent(
    @NotBlank @Size(max = 80) String name,
    @NotNull JsonNode spec,
    @NotNull @Size(max = 20) List<TestCase> tests) {}
