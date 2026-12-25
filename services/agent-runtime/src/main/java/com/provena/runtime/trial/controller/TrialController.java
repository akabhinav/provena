package com.provena.runtime.trial.controller;

import com.provena.platform.security.Caller;
import com.provena.runtime.trial.model.DecideCase;
import com.provena.runtime.trial.model.NewTrial;
import com.provena.runtime.trial.model.TrialRow;
import com.provena.runtime.trial.model.TrialView;
import com.provena.runtime.trial.service.ReadTrialsService;
import com.provena.runtime.trial.service.StartTrialService;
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

/** Tries an agent on old cases, next to what people did. */
@RestController
@RequestMapping("/v1")
public class TrialController {

  private final StartTrialService startTrialService;
  private final ReadTrialsService readTrialsService;

  public TrialController(StartTrialService startTrialService, ReadTrialsService readTrialsService) {
    this.startTrialService = startTrialService;
    this.readTrialsService = readTrialsService;
  }

  @PostMapping("/agents/{agentId}/trials")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public TrialRow start(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody NewTrial request) {
    return startTrialService.start(caller, agentId, request);
  }

  @GetMapping("/agents/{agentId}/trials")
  public List<TrialRow> list(Caller caller, @PathVariable UUID agentId) {
    return readTrialsService.list(caller, agentId);
  }

  @GetMapping("/trials/{trialId}")
  public TrialView read(Caller caller, @PathVariable UUID trialId) {
    return readTrialsService.read(caller, trialId);
  }

  @PutMapping("/trial-cases/{runId}/verdict")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void decide(
      Caller caller, @PathVariable UUID runId, @Valid @RequestBody DecideCase request) {
    readTrialsService.decide(caller, runId, request.verdict());
  }
}
