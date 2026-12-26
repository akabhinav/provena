package com.provena.runtime.channel.controller;

import com.provena.runtime.channel.model.OutsideEvent;
import com.provena.runtime.channel.service.ReceiveEventService;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** The open door for outside events. Nobody signs in here, so each event must carry a signature. */
@RestController
public class HookController {

  private final ReceiveEventService receiveEventService;

  public HookController(ReceiveEventService receiveEventService) {
    this.receiveEventService = receiveEventService;
  }

  @PostMapping("/v1/hooks/{channelId}")
  public Map<String, Object> receive(
      @PathVariable UUID channelId, @RequestHeader HttpHeaders headers, @RequestBody String body) {
    OutsideEvent event =
        new OutsideEvent(
            body,
            firstOf(headers, "X-Slack-Request-Timestamp", "X-Provena-Time"),
            firstOf(headers, "X-Slack-Signature", "X-Hub-Signature-256", "X-Provena-Signature"),
            headers.getFirst("X-Event-Id"));
    return receiveEventService.receive(channelId, event);
  }

  /** Slack and Meta have their own names for the same thing. */
  private static @Nullable String firstOf(HttpHeaders headers, String... names) {
    return Stream.of(names)
        .map(headers::getFirst)
        .filter(Objects::nonNull)
        .findFirst()
        .orElse(null);
  }
}
