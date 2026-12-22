package com.provena.studio.agent.model;

import com.provena.contract.evaluation.TestCase;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** A ready example to start from, with its first test cases. */
public record Template(
    String id, Domain domain, String title, String summary, JsonNode spec, List<TestCase> tests) {}
