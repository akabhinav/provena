package com.provena.runtime.memory.model;

import com.provena.spec.Memory;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A memory as people and agents read it. */
public record MemoryView(
    UUID memoryId,
    UUID agentId,
    String agentName,
    Memory.Kind kind,
    String text,
    boolean isPersonal,
    boolean isShared,
    boolean isTrusted,
    @Nullable UUID runId,
    @Nullable String confirmedBy,
    Instant createdAt,
    @Nullable Instant expiresAt) {

  public static MemoryView of(AgentMemory memory, String text) {
    return new MemoryView(
        memory.memoryId(),
        memory.agentId(),
        memory.agentName(),
        memory.kind(),
        text,
        memory.owner() != null,
        memory.isShared(),
        memory.isTrusted(),
        memory.runId(),
        memory.confirmedBy(),
        memory.createdAt(),
        memory.expiresAt());
  }
}
