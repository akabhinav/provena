package com.provena.runtime.run.controller;

import com.provena.contract.run.RunRecord;
import com.provena.platform.security.Caller;
import com.provena.runtime.run.model.AgentStats;
import com.provena.runtime.run.model.NewRun;
import com.provena.runtime.run.model.RunDetails;
import com.provena.runtime.run.model.RunFilter;
import com.provena.runtime.run.model.RunOrigin;
import com.provena.runtime.run.model.RunSummary;
import com.provena.runtime.run.model.StartRun;
import com.provena.runtime.run.model.StartedRun;
import com.provena.runtime.run.model.StepContent;
import com.provena.runtime.run.model.TalkTurn;
import com.provena.runtime.run.model.TeamMessageView;
import com.provena.runtime.run.service.ReadRunsService;
import com.provena.runtime.run.service.RunRecordService;
import com.provena.runtime.run.service.StartRunService;
import com.provena.runtime.run.service.StopRunsService;
import com.provena.runtime.run.service.TeamTalkService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Starts, shows and stops runs. */
@RestController
@RequestMapping("/v1")
public class RunController {

  private final StartRunService startRunService;
  private final ReadRunsService readRunsService;
  private final StopRunsService stopRunsService;
  private final TeamTalkService teamTalkService;
  private final RunRecordService runRecordService;

  public RunController(
      StartRunService startRunService,
      ReadRunsService readRunsService,
      StopRunsService stopRunsService,
      TeamTalkService teamTalkService,
      RunRecordService runRecordService) {
    this.startRunService = startRunService;
    this.readRunsService = readRunsService;
    this.stopRunsService = stopRunsService;
    this.teamTalkService = teamTalkService;
    this.runRecordService = runRecordService;
  }

  /** The key makes a retry safe: the same key gives the same run. */
  @PostMapping("/runs")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public StartedRun start(
      Caller caller,
      @RequestHeader("Idempotency-Key") String key,
      @Valid @RequestBody StartRun request) {
    RunOrigin origin = request.conversationId() == null ? RunOrigin.API : RunOrigin.CHAT;
    NewRun run =
        new NewRun(
            request.agentId(),
            origin,
            "user:" + caller.userId() + ":" + key,
            request.input(),
            false,
            true,
            request.conversationId(),
            null);
    return startRunService.start(caller, run);
  }

  @GetMapping("/runs")
  public List<RunSummary> list(Caller caller, @ParameterObject RunFilter filter) {
    return readRunsService.list(caller, filter);
  }

  /** What the agents of this case said to each other. It is empty if they do not talk. */
  @GetMapping("/runs/{runId}/messages")
  public List<TeamMessageView> messages(Caller caller, @PathVariable UUID runId) {
    readRunsService.requireVisible(caller, runId);
    return teamTalkService.show(caller.tenantId(), runId);
  }

  @GetMapping("/runs/{runId}")
  public RunDetails read(Caller caller, @PathVariable UUID runId) {
    return readRunsService.read(caller, runId);
  }

  @GetMapping("/runs/{runId}/earlier-turns")
  public List<TalkTurn> earlierTurns(Caller caller, @PathVariable UUID runId) {
    return readRunsService.readEarlierTurns(caller, runId);
  }

  @GetMapping("/runs/{runId}/steps/{key}")
  public StepContent readStep(Caller caller, @PathVariable UUID runId, @PathVariable String key) {
    return readRunsService.readStep(caller, runId, key);
  }

  @GetMapping("/runs/{runId}/record")
  public RunRecord readRecord(Caller caller, @PathVariable UUID runId) {
    return runRecordService.read(caller, runId);
  }

  @PostMapping("/runs/{runId}/stop")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void stop(Caller caller, @PathVariable UUID runId) {
    stopRunsService.stop(caller, runId);
  }

  @GetMapping("/stats")
  public List<AgentStats> stats(Caller caller, @RequestParam(defaultValue = "30") int days) {
    return readRunsService.countByDay(caller, days);
  }
}
