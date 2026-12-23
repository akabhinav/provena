package com.provena.runtime.run.model;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A message between two agents, with its words, as people see it. */
public record TeamMessageView(
    UUID messageId,
    TeamMessage.Kind kind,
    String from,
    String to,
    UUID fromRunId,
    @Nullable UUID toRunId,
    String text,
    @Nullable String answer,
    TeamMessage.Status status,
    Instant sentAt,
    @Nullable Instant answeredAt) {}
