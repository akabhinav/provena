package com.provena.studio.pipeline.model;

/** A new key. This is the only time that its secret is shown. */
public record MadeKey(PipelineKey key, String secret) {}
