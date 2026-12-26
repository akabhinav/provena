package com.provena.runtime.channel.model;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A door through which outside events reach an agent. The allowed senders of a website chat are the
 * websites that may show it. The account is the number of the company in WhatsApp.
 */
public record Channel(
    UUID channelId,
    UUID agentId,
    Kind kind,
    String name,
    byte[] lockedSecret,
    byte @Nullable [] lockedBotToken,
    List<String> allowedSenders,
    @Nullable Integer mostPerDay,
    @Nullable String account) {

  /** What stands outside the door. */
  public enum Kind {
    WEBHOOK,
    EMAIL,
    SLACK,
    A2A,
    WEBSITE,
    WHATSAPP
  }
}
