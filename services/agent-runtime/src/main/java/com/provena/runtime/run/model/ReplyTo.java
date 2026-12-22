package com.provena.runtime.run.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Where the answer goes when the run ends. The address depends on the channel, such as a thread.
 */
public record ReplyTo(UUID channelId, String address, @Nullable String thread) {}
