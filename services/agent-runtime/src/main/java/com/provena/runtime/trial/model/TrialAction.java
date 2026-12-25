package com.provena.runtime.trial.model;

import java.util.Map;

/** Something that the agent would have done, alone or after a person said yes. */
public record TrialAction(String tool, Map<String, Object> arguments, boolean wouldAsk) {}
