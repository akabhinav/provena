package com.provena.studio.testing.controller;

import com.provena.platform.security.Caller;
import com.provena.studio.testing.model.CaseFromRun;
import com.provena.studio.testing.model.SaveTestCase;
import com.provena.studio.testing.model.SavedTestCase;
import com.provena.studio.testing.service.TestCaseService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lets people write, draft and confirm test cases. */
@RestController
@RequestMapping("/v1/agents/{agentId}/test-cases")
public class TestCaseController {

  private final TestCaseService testCaseService;

  public TestCaseController(TestCaseService testCaseService) {
    this.testCaseService = testCaseService;
  }

  @GetMapping
  public List<SavedTestCase> list(Caller caller, @PathVariable UUID agentId) {
    return testCaseService.list(caller, agentId);
  }

  @PutMapping
  public SavedTestCase save(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody SaveTestCase request) {
    return testCaseService.save(caller, agentId, request);
  }

  @DeleteMapping("/{caseId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(Caller caller, @PathVariable UUID agentId, @PathVariable UUID caseId) {
    testCaseService.delete(caller, agentId, caseId);
  }

  @PostMapping("/draft")
  public List<SavedTestCase> draft(Caller caller, @PathVariable UUID agentId) {
    return testCaseService.draft(caller, agentId);
  }

  @PostMapping("/from-run")
  @ResponseStatus(HttpStatus.CREATED)
  public SavedTestCase addFromRun(
      Caller caller, @PathVariable UUID agentId, @Valid @RequestBody CaseFromRun request) {
    return testCaseService.addFromRun(caller, agentId, request.runId());
  }
}
