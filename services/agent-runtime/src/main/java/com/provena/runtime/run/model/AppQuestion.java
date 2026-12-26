package com.provena.runtime.run.model;

import java.util.Map;

/** A call to an app that a model shall play, and what the played apps answered before. */
public record AppQuestion(
    String tool, String does, Map<String, Object> values, Map<String, Object> earlier) {}
