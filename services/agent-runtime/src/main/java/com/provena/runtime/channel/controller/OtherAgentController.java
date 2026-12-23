package com.provena.runtime.channel.controller;

import com.provena.runtime.channel.service.OtherAgentService;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tools.jackson.databind.JsonNode;

/** The door for agents of other platforms. They show the secret of the channel in each request. */
@RestController
@RequestMapping("/v1/hooks/{channelId}")
public class OtherAgentController {

  private final OtherAgentService otherAgentService;

  public OtherAgentController(OtherAgentService otherAgentService) {
    this.otherAgentService = otherAgentService;
  }

  @GetMapping("/.well-known/agent-card.json")
  public Map<String, Object> card(@PathVariable UUID channelId) {
    String address =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/v1/hooks/" + channelId + "/a2a")
            .toUriString();
    return otherAgentService.card(channelId, address);
  }

  @PostMapping("/a2a")
  public Map<String, Object> receive(
      @PathVariable UUID channelId,
      @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) @Nullable String secret,
      @RequestHeader(name = "A2A-Version", required = false) @Nullable String version,
      @RequestBody JsonNode body) {
    return otherAgentService.receive(channelId, secret, version, body);
  }
}
