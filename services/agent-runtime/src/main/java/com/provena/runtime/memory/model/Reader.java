package com.provena.runtime.memory.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Who wants to read memories: an agent, for one person or for nobody in particular. */
public record Reader(
    UUID tenantId, UUID agentId, @Nullable String owner, boolean seesCompany, boolean seesShared) {}
