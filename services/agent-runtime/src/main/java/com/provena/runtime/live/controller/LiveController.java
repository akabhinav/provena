package com.provena.runtime.live.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.live.service.WatchRunService;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Lets a browser follow a run. */
@RestController
public class LiveController {

  private final WatchRunService watchRunService;

  public LiveController(WatchRunService watchRunService) {
    this.watchRunService = watchRunService;
  }

  @GetMapping(path = "/v1/runs/{runId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter watch(
      Caller caller,
      @PathVariable UUID runId,
      @RequestHeader(name = "Last-Event-ID", required = false) @Nullable String lastEventId) {
    return watchRunService.watch(caller, runId, lastEventId);
  }
}
