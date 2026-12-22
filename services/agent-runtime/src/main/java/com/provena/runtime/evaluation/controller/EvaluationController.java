package com.provena.runtime.evaluation.controller;

import com.provena.contract.evaluation.EvaluationReport;
import com.provena.contract.evaluation.EvaluationRequest;
import com.provena.platform.security.Caller;
import com.provena.runtime.evaluation.service.EvaluateVersionService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Runs tests for the studio. */
@RestController
@RequestMapping("/internal/evaluations")
public class EvaluationController {

  private final EvaluateVersionService evaluateVersionService;

  public EvaluationController(EvaluateVersionService evaluateVersionService) {
    this.evaluateVersionService = evaluateVersionService;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void start(Caller caller, @Valid @RequestBody EvaluationRequest request) {
    evaluateVersionService.start(caller, request);
  }

  @GetMapping("/{evaluationId}")
  public EvaluationReport report(Caller caller, @PathVariable UUID evaluationId) {
    return evaluateVersionService.report(caller, evaluationId);
  }
}
