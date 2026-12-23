package com.provena.runtime.channel.model;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A door through which outside events reach an agent. */
public record Channel(
    UUID channelId,
    UUID agentId,
    Kind kind,
    String name,
    byte[] lockedSecret,
    byte @Nullable [] lockedBotToken,
    List<String> allowedSenders) {

  /** What stands outside the door. */
  public enum Kind {
    WEBHOOK,
    EMAIL,
    SLACK,
    A2A
  }
}
