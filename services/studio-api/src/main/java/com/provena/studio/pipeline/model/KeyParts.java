package com.provena.studio.pipeline.model;

import java.util.UUID;

/** What a key says about itself, before it is checked. */
public record KeyParts(UUID tenantId, UUID keyId, byte[] hash) {}
