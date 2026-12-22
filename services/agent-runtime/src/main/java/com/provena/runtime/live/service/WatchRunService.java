package com.provena.runtime.live.service;

import com.provena.platform.security.Caller;
import com.provena.runtime.live.client.LiveEvents;
import com.provena.runtime.live.model.LiveEvent;
import com.provena.runtime.run.service.ReadRunsService;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Sends the events of a run to a browser as they happen. */
@Service
public class WatchRunService {

  private static final Duration LONGEST_WATCH = Duration.ofMinutes(30);
  private static final Duration WAIT = Duration.ofSeconds(1);

  private final ReadRunsService readRunsService;
  private final LiveEvents liveEvents;
  private final ExecutorService watchers = Executors.newVirtualThreadPerTaskExecutor();

  public WatchRunService(ReadRunsService readRunsService, LiveEvents liveEvents) {
    this.readRunsService = readRunsService;
    this.liveEvents = liveEvents;
  }

  /** A browser that comes back sends the last event it saw, and gets everything after it. */
  public SseEmitter watch(Caller caller, UUID runId, @Nullable String lastEventId) {
    readRunsService.requireVisible(caller, runId);
    SseEmitter browser = new SseEmitter(LONGEST_WATCH.toMillis());
    watchers.submit(() -> send(caller, runId, lastEventId == null ? "0" : lastEventId, browser));
    return browser;
  }

  private void send(Caller caller, UUID runId, String firstEventId, SseEmitter browser) {
    String lastEventId = firstEventId;
    Instant end = Instant.now().plus(LONGEST_WATCH);
    try {
      while (Instant.now().isBefore(end)) {
        List<Map.Entry<String, LiveEvent>> events = liveEvents.readAfter(runId, lastEventId, WAIT);
        for (Map.Entry<String, LiveEvent> event : events) {
          browser.send(SseEmitter.event().id(event.getKey()).data(event.getValue()));
          lastEventId = event.getKey();
        }
        boolean isOver = readRunsService.requireVisible(caller, runId).status().isOver();
        if (events.isEmpty() && isOver) {
          browser.send(SseEmitter.event().name("end").data("{}"));
          browser.complete();
          return;
        }
        if (events.isEmpty()) {
          // Without a sign of life, a proxy would close a quiet connection.
          browser.send(SseEmitter.event().comment("waiting"));
        }
      }
      browser.complete();
    } catch (IOException | RuntimeException closed) {
      // The person closed the page, or this server stops. The page opens a new line if it needs
      // one.
      browser.complete();
    }
  }

  @PreDestroy
  void stop() {
    watchers.shutdownNow();
  }
}
