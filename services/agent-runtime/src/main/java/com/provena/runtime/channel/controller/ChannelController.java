package com.provena.runtime.channel.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.channel.model.ChannelView;
import com.provena.runtime.channel.model.NewChannel;
import com.provena.runtime.channel.service.ChannelService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets builders open and close channels. */
@RestController
@RequestMapping("/v1/channels")
public class ChannelController {

  private final ChannelService channelService;

  public ChannelController(ChannelService channelService) {
    this.channelService = channelService;
  }

  @GetMapping
  public List<ChannelView> list(Caller caller) {
    return channelService.list(caller);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ChannelView add(Caller caller, @Valid @RequestBody NewChannel request) {
    return channelService.add(caller, request);
  }

  @DeleteMapping("/{channelId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(Caller caller, @PathVariable UUID channelId) {
    channelService.remove(caller, channelId);
  }
}
