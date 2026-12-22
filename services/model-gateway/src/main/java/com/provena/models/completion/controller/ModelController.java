package com.provena.models.completion.controller;

import com.provena.contract.completion.CompletionRequest;
import com.provena.contract.completion.CompletionResponse;
import com.provena.models.completion.service.ModelCallService;
import com.provena.platform.security.Caller;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Receives questions for models from other Provena services. */
@RestController
@RequestMapping("/internal/completions")
public class ModelController {

  private final ModelCallService modelCallService;

  public ModelController(ModelCallService modelCallService) {
    this.modelCallService = modelCallService;
  }

  @PostMapping
  public CompletionResponse complete(Caller caller, @Valid @RequestBody CompletionRequest request) {
    return modelCallService.complete(caller.tenantId(), request);
  }
}
