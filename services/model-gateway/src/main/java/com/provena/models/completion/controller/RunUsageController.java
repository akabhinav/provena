package com.provena.models.completion.controller;

import com.provena.contract.completion.RunUsage;
import com.provena.models.completion.service.ReadUsageService;
import com.provena.platform.security.Caller;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells other Provena services what one run has used so far. */
@RestController
@RequestMapping("/internal/usage/runs")
public class RunUsageController {

  private final ReadUsageService readUsageService;

  public RunUsageController(ReadUsageService readUsageService) {
    this.readUsageService = readUsageService;
  }

  @GetMapping("/{runId}")
  public RunUsage ofRun(Caller caller, @PathVariable UUID runId) {
    return readUsageService.ofRun(caller.tenantId(), runId);
  }
}
