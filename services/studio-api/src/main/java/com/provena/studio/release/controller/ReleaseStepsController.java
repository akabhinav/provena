package com.provena.studio.release.controller;

import com.provena.contract.run.StartedTry;
import com.provena.platform.security.Caller;
import com.provena.release.model.Deployment;
import com.provena.studio.release.model.AgentVersion;
import com.provena.studio.release.model.AutonomyOffer;
import com.provena.studio.release.model.ChangeDeployment;
import com.provena.studio.release.model.NewVersion;
import com.provena.studio.release.model.TryDraft;
import com.provena.studio.release.service.AutonomyService;
import com.provena.studio.release.service.PublishService;
import com.provena.studio.release.service.TestVersionService;
import com.provena.studio.release.service.TryDraftService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets people test, publish, pause and roll back agents. */
@RestController
@RequestMapping("/v1/agents/{agentId}")
public class ReleaseStepsController {

  private final TestVersionService testVersionService;
  private final TryDraftService tryDraftService;
  private final PublishService publishService;
  private final AutonomyService autonomyService;

  public ReleaseStepsController(
      TestVersionService testVersionService,
      TryDraftService tryDraftService,
      PublishService publishService,
      AutonomyService autonomyService) {
    this.testVersionService = testVersionService;
    this.tryDraftService = tryDraftService;
    this.publishService = publishService;
    this.autonomyService = autonomyService;
  }

  @GetMapping("/versions")
  public List<AgentVersion> list(Caller caller, @PathVariable UUID agentId) {
    return testVersionService.list(caller, agentId);
  }

  @PostMapping("/versions")
  @ResponseStatus(HttpStatus.CREATED)
  public AgentVersion create(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody NewVersion request) {
    return testVersionService.create(caller, agentId, request);
  }

  /** Nothing real happens: a model plays the apps. */
  @PostMapping("/draft/runs")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public StartedTry tryDraft(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody TryDraft request) {
    return tryDraftService.start(caller, agentId, request);
  }

  @PostMapping("/versions/{version}/publish")
  public Deployment publish(Caller caller, @PathVariable UUID agentId, @PathVariable int version) {
    return publishService.publish(caller, agentId, version);
  }

  @PutMapping("/deployment")
  public Deployment change(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody ChangeDeployment request) {
    return publishService.change(caller, agentId, request);
  }

  /** True when every service knows the newest state. */
  @GetMapping("/deployment/sent")
  public boolean isSent(Caller caller, @PathVariable UUID agentId) {
    return publishService.isSent(caller, agentId);
  }

  @GetMapping("/autonomy-offers")
  public List<AutonomyOffer> offers(Caller caller, @PathVariable UUID agentId) {
    return autonomyService.offers(caller, agentId);
  }
}
