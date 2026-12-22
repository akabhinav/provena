package com.provena.platform.http;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Stops calling something that keeps failing, and tries again after a pause. */
public class CircuitBreaker {

  private final int failuresToOpen;
  private final Duration pause;
  private final Clock clock;
  private int failuresInARow;
  private Instant closedAgainAt = Instant.MIN;

  public CircuitBreaker(int failuresToOpen, Duration pause, Clock clock) {
    this.failuresToOpen = failuresToOpen;
    this.pause = pause;
    this.clock = clock;
  }

  public synchronized boolean allowsCalls() {
    return !clock.instant().isBefore(closedAgainAt);
  }

  public synchronized void recordSuccess() {
    failuresInARow = 0;
  }

  /** After the pause, a single new failure opens the breaker again. */
  public synchronized void recordFailure() {
    failuresInARow++;
    if (failuresInARow >= failuresToOpen) {
      closedAgainAt = clock.instant().plus(pause);
    }
  }
}
