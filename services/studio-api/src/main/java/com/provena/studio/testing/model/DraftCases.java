package com.provena.studio.testing.model;

import org.jspecify.annotations.Nullable;

/** Asks for drafted cases. With a collection, they come from the documents in it. */
public record DraftCases(@Nullable String collection) {}
