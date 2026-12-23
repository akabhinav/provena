package com.provena.studio.agent.model;

import com.provena.contract.evaluation.TestCase;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * A ready example to start from, with its first test cases. Examples that work together name the
 * same project.
 */
public record Template(
    String id,
    Domain domain,
    @Nullable String project,
    String title,
    String summary,
    JsonNode spec,
    List<TestCase> tests) {}
