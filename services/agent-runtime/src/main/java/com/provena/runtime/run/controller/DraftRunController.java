package com.provena.runtime.run.controller;

import com.provena.contract.run.StartedTry;
import com.provena.contract.run.TryRequest;
import com.provena.platform.security.Caller;
import com.provena.runtime.run.service.TryDraftService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets the studio try drafts. */
@RestController
@RequestMapping("/internal/draft-runs")
public class DraftRunController {

  private final TryDraftService tryDraftService;

  public DraftRunController(TryDraftService tryDraftService) {
    this.tryDraftService = tryDraftService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  public StartedTry start(Caller caller, @Valid @RequestBody TryRequest request) {
    return tryDraftService.start(caller, request);
  }
}
