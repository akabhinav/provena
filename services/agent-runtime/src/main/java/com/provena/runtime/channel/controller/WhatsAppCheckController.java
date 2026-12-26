package com.provena.runtime.channel.controller;

import com.provena.runtime.channel.model.WhatsAppCheck;
import com.provena.runtime.channel.service.WhatsAppService;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Answers the question with which Meta checks an address before it sends messages there. */
@RestController
public class WhatsAppCheckController {

  private final WhatsAppService whatsAppService;

  public WhatsAppCheckController(WhatsAppService whatsAppService) {
    this.whatsAppService = whatsAppService;
  }

  @GetMapping(path = "/v1/hooks/{channelId}", produces = MediaType.TEXT_PLAIN_VALUE)
  public String confirm(
      @PathVariable UUID channelId,
      @RequestParam("hub.mode") String mode,
      @RequestParam("hub.verify_token") String token,
      @RequestParam("hub.challenge") String challenge) {
    return whatsAppService.confirm(channelId, new WhatsAppCheck(mode, token, challenge));
  }
}
