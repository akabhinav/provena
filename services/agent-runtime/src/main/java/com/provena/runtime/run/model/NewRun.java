package com.provena.runtime.run.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A run that is about to be saved. The event key makes sure that one event starts one run. */
public record NewRun(
    UUID agentId,
    RunOrigin origin,
    String eventKey,
    String input,
    boolean isOutsideText,
    boolean isForUser,
    @Nullable UUID conversationId,
    @Nullable ReplyTo replyTo) {}
