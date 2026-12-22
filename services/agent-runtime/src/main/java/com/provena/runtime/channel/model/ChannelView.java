package com.provena.runtime.channel.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A channel as people see it. The secret is shown only once, right after it is made. */
public record ChannelView(
    UUID channelId,
    UUID agentId,
    Channel.Kind kind,
    String name,
    String path,
    @Nullable String secret) {}
