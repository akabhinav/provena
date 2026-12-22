package com.provena.contract.completion;

import java.util.Map;

/** A tool that the model may ask for. */
public record ToolOffer(String name, String description, Map<String, Object> inputSchema) {}
