package com.provena.studio.testing.model;

import com.provena.contract.evaluation.TestCase;
import jakarta.validation.constraints.NotNull;

/** A test case as a person entered or confirmed it. */
public record SaveTestCase(@NotNull TestCase content, boolean isConfirmed) {}
