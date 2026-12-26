package com.provena.tools.call.controller;

import com.provena.contract.run.ForgetRuns;
import com.provena.platform.security.Caller;
import com.provena.tools.call.service.ForgetCallsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Deletes what the apps answered in runs that are gone. */
@RestController
@RequestMapping("/internal/forgotten-runs")
public class ForgottenRunController {

  private final ForgetCallsService forgetCallsService;

  public ForgottenRunController(ForgetCallsService forgetCallsService) {
    this.forgetCallsService = forgetCallsService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void forget(Caller caller, @Valid @RequestBody ForgetRuns request) {
    forgetCallsService.forget(caller, request.runIds());
  }
}
