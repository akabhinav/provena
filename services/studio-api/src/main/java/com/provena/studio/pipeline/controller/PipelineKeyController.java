package com.provena.studio.pipeline.controller;

import com.provena.platform.security.Caller;
import com.provena.studio.pipeline.model.MadeKey;
import com.provena.studio.pipeline.model.NewKey;
import com.provena.studio.pipeline.model.PipelineKey;
import com.provena.studio.pipeline.service.PipelineKeyService;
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

/** Keys for build pipelines. */
@RestController
@RequestMapping("/v1/agents/{agentId}/pipeline-keys")
public class PipelineKeyController {

  private final PipelineKeyService pipelineKeyService;

  public PipelineKeyController(PipelineKeyService pipelineKeyService) {
    this.pipelineKeyService = pipelineKeyService;
  }

  @GetMapping
  public List<PipelineKey> list(Caller caller, @PathVariable UUID agentId) {
    return pipelineKeyService.list(caller, agentId);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public MadeKey add(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody NewKey request) {
    return pipelineKeyService.add(caller, agentId, request);
  }

  @DeleteMapping("/{keyId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(Caller caller, @PathVariable UUID agentId, @PathVariable UUID keyId) {
    pipelineKeyService.remove(caller, agentId, keyId);
  }
}
