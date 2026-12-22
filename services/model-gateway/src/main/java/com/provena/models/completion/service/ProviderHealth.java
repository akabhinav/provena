package com.provena.models.completion.service;

import com.provena.platform.http.CircuitBreaker;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Remembers which providers are failing right now. */
@Component
public class ProviderHealth {

  private static final int FAILURES_TO_SKIP = 3;
  private static final Duration PAUSE = Duration.ofSeconds(30);

  private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

  public CircuitBreaker of(String provider) {
    return breakers.computeIfAbsent(
        provider, name -> new CircuitBreaker(FAILURES_TO_SKIP, PAUSE, Clock.systemUTC()));
  }
}
