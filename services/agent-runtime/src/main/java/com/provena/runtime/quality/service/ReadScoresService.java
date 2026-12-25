package com.provena.runtime.quality.service;

import com.provena.contract.evaluation.MetricScore;
import com.provena.platform.security.Caller;
import com.provena.runtime.run.service.ReadRunsService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Shows the scores of a run to people who may see the run. */
@Service
public class ReadScoresService {

  private final ReadRunsService readRunsService;
  private final ScoreRunService scoreRunService;

  public ReadScoresService(ReadRunsService readRunsService, ScoreRunService scoreRunService) {
    this.readRunsService = readRunsService;
    this.scoreRunService = scoreRunService;
  }

  public List<MetricScore> ofRun(Caller caller, UUID runId) {
    readRunsService.requireVisible(caller, runId);
    return scoreRunService.scoresOf(caller.tenantId(), runId);
  }
}
