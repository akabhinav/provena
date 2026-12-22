package com.provena.runtime.evaluation.model;

import java.util.Map;

/** One tool call that a test run made, and how it ended. */
public record ToolUse(String tool, Map<String, Object> arguments, String status) {}
