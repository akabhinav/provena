package com.provena.runtime.channel.controller;

import com.provena.runtime.channel.model.OutsideEvent;
import com.provena.runtime.channel.service.ReceiveEventService;
import java.util.Map;
import java.util.UUID;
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
    boolean isSlack = headers.getFirst("X-Slack-Signature") != null;
    OutsideEvent event =
        new OutsideEvent(
            body,
            headers.getFirst(isSlack ? "X-Slack-Request-Timestamp" : "X-Provena-Time"),
            headers.getFirst(isSlack ? "X-Slack-Signature" : "X-Provena-Signature"),
            headers.getFirst("X-Event-Id"));
    return receiveEventService.receive(channelId, event);
  }
}
