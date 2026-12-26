package com.provena.runtime.channel.controller;

import com.provena.runtime.channel.model.ChatWindow;
import com.provena.runtime.channel.model.VisitorAnswer;
import com.provena.runtime.channel.model.VisitorMessage;
import com.provena.runtime.channel.service.WebsiteChatService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The door for visitors of a website. The key in the header tells one visitor from another. */
@RestController
@RequestMapping("/v1/hooks/{channelId}/chat")
public class WebsiteChatController {

  private static final String VISITOR = "X-Visitor-Key";

  private final WebsiteChatService websiteChatService;

  public WebsiteChatController(WebsiteChatService websiteChatService) {
    this.websiteChatService = websiteChatService;
  }

  @GetMapping
  public ChatWindow window(@PathVariable UUID channelId) {
    return websiteChatService.window(channelId);
  }

  @PostMapping
  public VisitorAnswer send(
      @PathVariable UUID channelId,
      @RequestHeader(VISITOR) String key,
      @Valid @RequestBody VisitorMessage message) {
    return websiteChatService.send(channelId, key, message);
  }

  @GetMapping("/{runId}")
  public VisitorAnswer look(
      @PathVariable UUID channelId, @RequestHeader(VISITOR) String key, @PathVariable UUID runId) {
    return websiteChatService.look(channelId, key, runId);
  }
}
