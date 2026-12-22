package com.provena.tools.call.rules;

import java.time.Duration;
import java.time.Instant;

/** Decides when an earlier try can no longer reach the app. */
public final class EarlierTryRules {

  // Longer than the slowest app call, so nothing can still be on its way.
  private static final Duration LONGEST_TRY = Duration.ofSeconds(30);

  private EarlierTryRules() {}

  public static int secondsUntilOver(Instant sentAt, Instant now) {
    long millisLeft = Duration.between(now, sentAt.plus(LONGEST_TRY)).toMillis();
    return millisLeft <= 0 ? 0 : (int) Math.ceilDiv(millisLeft, 1000);
  }
}
