package com.provena.spec.design;

import com.provena.spec.AgentSpec;
import com.provena.spec.ToolDescription;
import java.util.Map;
import java.util.Set;

/** What the rules need to know about the world outside the spec. */
public record DesignFacts(
    Map<String, ToolDescription> tools,
    Set<String> knowledgeSources,
    Map<String, AgentSpec> otherAgents) {}
