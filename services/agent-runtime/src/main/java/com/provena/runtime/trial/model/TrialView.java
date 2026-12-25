package com.provena.runtime.trial.model;

import java.util.List;

/** A trial with all its cases. */
public record TrialView(TrialRow trial, List<TrialCaseView> cases) {}
