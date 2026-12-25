package com.provena.studio.pipeline.controller;

import com.provena.studio.pipeline.model.StartTest;
import com.provena.studio.pipeline.model.TestStatus;
import com.provena.studio.pipeline.service.PipelineTestService;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Starts tests from a build pipeline. No person signs in here, so the key is checked instead. */
@RestController
@RequestMapping("/v1/hooks/pipeline/tests")
public class PipelineTestController {

  private final PipelineTestService pipelineTestService;

  public PipelineTestController(PipelineTestService pipelineTestService) {
    this.pipelineTestService = pipelineTestService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  public TestStatus start(
      @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) @Nullable String key,
      @Valid @RequestBody StartTest request) {
    return pipelineTestService.start(key, request);
  }

  @GetMapping("/{version}")
  public TestStatus read(
      @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) @Nullable String key,
      @PathVariable int version) {
    return pipelineTestService.read(key, version);
  }
}
