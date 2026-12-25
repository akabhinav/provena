package com.provena.runtime.quality.controller;

import com.provena.contract.evaluation.MetricScore;
import com.provena.platform.security.Caller;
import com.provena.runtime.quality.model.LiveCheck;
import com.provena.runtime.quality.model.LiveQuality;
import com.provena.runtime.quality.model.QualityAlert;
import com.provena.runtime.quality.service.LiveQualityService;
import com.provena.runtime.quality.service.QualityAlertService;
import com.provena.runtime.quality.service.ReadScoresService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** How well agents work, as measured by the AI judge. */
@RestController
@RequestMapping("/v1")
public class QualityController {

  private final ReadScoresService readScoresService;
  private final LiveQualityService liveQualityService;
  private final QualityAlertService qualityAlertService;

  public QualityController(
      ReadScoresService readScoresService,
      LiveQualityService liveQualityService,
      QualityAlertService qualityAlertService) {
    this.readScoresService = readScoresService;
    this.liveQualityService = liveQualityService;
    this.qualityAlertService = qualityAlertService;
  }

  @GetMapping("/quality-alerts")
  public List<QualityAlert> openAlerts(Caller caller) {
    return qualityAlertService.findOpen(caller);
  }

  @GetMapping("/agents/{agentId}/live-quality")
  public LiveQuality liveQuality(
      Caller caller, @PathVariable UUID agentId, @RequestParam(defaultValue = "30") int days) {
    return liveQualityService.read(caller, agentId, days);
  }

  @PutMapping("/agents/{agentId}/live-check")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void saveLiveCheck(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody LiveCheck check) {
    liveQualityService.save(caller, agentId, check);
  }

  @GetMapping("/runs/{runId}/scores")
  public List<MetricScore> scoresOfRun(Caller caller, @PathVariable UUID runId) {
    return readScoresService.ofRun(caller, runId);
  }
}
