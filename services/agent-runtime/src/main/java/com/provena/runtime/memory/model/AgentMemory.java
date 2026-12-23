package com.provena.runtime.memory.model;

import com.provena.spec.Memory;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One thing that an agent keeps from one run to the next.
 *
 * @param owner the only person whose runs may read it, or nothing if all runs of the agent may
 * @param isFromOutside true if the agent had read text from outside when it saved this
 * @param runId the run that saved it, or nothing if a person wrote it
 */
public record AgentMemory(
    UUID memoryId,
    UUID agentId,
    String agentName,
    Memory.Kind kind,
    @Nullable String owner,
    boolean isShared,
    boolean isFromOutside,
    byte[] lockedText,
    @Nullable UUID runId,
    @Nullable String confirmedBy,
    Instant createdAt,
    @Nullable Instant expiresAt) {

  /** What may hold a trick is only information, until a person has confirmed it. */
  public boolean isTrusted() {
    return !isFromOutside || confirmedBy != null;
  }
}
