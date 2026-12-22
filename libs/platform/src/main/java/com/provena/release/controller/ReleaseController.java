package com.provena.release.controller;

import com.provena.platform.security.Caller;
import com.provena.release.model.ReleaseMessage;
import com.provena.release.service.ReceiveReleaseService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Receives releases from the studio. */
@RestController
@RequestMapping("/internal/releases")
public class ReleaseController {

  private final ReceiveReleaseService receiveReleaseService;

  public ReleaseController(ReceiveReleaseService receiveReleaseService) {
    this.receiveReleaseService = receiveReleaseService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void receive(Caller caller, @RequestBody ReleaseMessage message) {
    receiveReleaseService.receive(caller.tenantId(), message);
  }
}
