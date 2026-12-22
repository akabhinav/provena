package com.provena.models.completion.controller;

import com.provena.models.completion.service.SandboxModelService;
import com.provena.platform.security.Caller;
import com.provena.platform.security.SandboxRun;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Lets custom agents in a sandbox call a model with any OpenAI-style library. */
@RestController
@RequestMapping("/sandbox/v1/chat/completions")
public class SandboxModelController {

  private final SandboxModelService sandboxModelService;

  public SandboxModelController(SandboxModelService sandboxModelService) {
    this.sandboxModelService = sandboxModelService;
  }

  @PostMapping
  public Map<String, Object> complete(Caller caller, SandboxRun run, @RequestBody JsonNode body) {
    return sandboxModelService.complete(caller.tenantId(), run, body);
  }
}
