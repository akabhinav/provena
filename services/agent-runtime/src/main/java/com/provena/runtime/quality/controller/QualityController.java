package com.provena.runtime.quality.controller;

import com.provena.contract.evaluation.MetricScore;
import com.provena.platform.security.Caller;
import com.provena.runtime.quality.service.ReadScoresService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** How well agents work, as measured by the AI judge. */
@RestController
@RequestMapping("/v1")
public class QualityController {

  private final ReadScoresService readScoresService;

  public QualityController(ReadScoresService readScoresService) {
    this.readScoresService = readScoresService;
  }

  @GetMapping("/runs/{runId}/scores")
  public List<MetricScore> scoresOfRun(Caller caller, @PathVariable UUID runId) {
    return readScoresService.ofRun(caller, runId);
  }
}
