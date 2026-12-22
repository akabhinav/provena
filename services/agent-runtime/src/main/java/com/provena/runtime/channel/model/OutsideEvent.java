package com.provena.runtime.channel.model;

import org.jspecify.annotations.Nullable;

/** An event as it came in: the raw body, and the headers that prove where it is from. */
public record OutsideEvent(
    String body, @Nullable String time, @Nullable String signature, @Nullable String eventId) {}
