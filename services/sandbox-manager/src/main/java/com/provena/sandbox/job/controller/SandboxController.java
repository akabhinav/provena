package com.provena.sandbox.job.controller;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.sandbox.job.service.RunSandboxService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Takes jobs from the runtime and the tool gateway. */
@RestController
@RequestMapping("/internal/sandboxes")
public class SandboxController {

  private final RunSandboxService runSandboxService;

  public SandboxController(RunSandboxService runSandboxService) {
    this.runSandboxService = runSandboxService;
  }

  @PostMapping
  public SandboxResult run(@Valid @RequestBody SandboxJob job) {
    return runSandboxService.run(job);
  }
}
