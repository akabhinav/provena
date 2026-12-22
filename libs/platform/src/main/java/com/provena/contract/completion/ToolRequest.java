package com.provena.contract.completion;

import java.util.Map;

/** The model asks for a tool. It cannot use one by itself. */
public record ToolRequest(String id, String name, Map<String, Object> arguments) {}
