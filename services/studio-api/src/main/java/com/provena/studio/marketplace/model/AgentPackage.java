package com.provena.studio.marketplace.model;

import com.provena.platform.signing.SignedText;
import java.time.Instant;
import java.util.UUID;

/** An agent that one company shares with others. */
public record AgentPackage(
    UUID packageId,
    UUID publisherTenant,
    String publisherName,
    String shortName,
    int version,
    String summary,
    SignedText signed,
    Status status,
    int installs,
    Instant createdAt) {

  /** Our own team looks at each package before others can see it. */
  public enum Status {
    IN_REVIEW,
    LISTED,
    BLOCKED
  }
}
