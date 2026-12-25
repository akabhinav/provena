package com.provena.runtime.approval.controller;

import com.provena.contract.approval.UseApproval;
import com.provena.contract.approval.UsedApproval;
import com.provena.contract.run.SuggestionStats;
import com.provena.platform.security.Caller;
import com.provena.runtime.approval.model.Approval;
import com.provena.runtime.approval.model.Decide;
import com.provena.runtime.approval.model.DecidedApproval;
import com.provena.runtime.approval.service.DecideApprovalService;
import com.provena.runtime.approval.service.ReportApprovalsService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Shows cards to people and takes their decisions. */
@RestController
public class ApprovalController {

  private final DecideApprovalService decideApprovalService;
  private final ReportApprovalsService reportApprovalsService;

  public ApprovalController(
      DecideApprovalService decideApprovalService, ReportApprovalsService reportApprovalsService) {
    this.decideApprovalService = decideApprovalService;
    this.reportApprovalsService = reportApprovalsService;
  }

  @GetMapping("/v1/approvals")
  public List<Approval> list(Caller caller, @RequestParam(defaultValue = "false") boolean decided) {
    return decideApprovalService.list(caller, decided);
  }

  @GetMapping("/v1/approvals/decided")
  public List<DecidedApproval> listDecided(
      Caller caller, @RequestParam LocalDate from, @RequestParam LocalDate to) {
    return reportApprovalsService.read(caller, from, to);
  }

  @PostMapping("/v1/approvals/{approvalId}/decision")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void decide(
      Caller caller, @PathVariable UUID approvalId, @Valid @RequestBody Decide decision) {
    decideApprovalService.decide(caller, approvalId, decision);
  }

  @PostMapping("/internal/approvals/{approvalId}/use")
  public UsedApproval use(
      Caller caller, @PathVariable UUID approvalId, @RequestBody UseApproval request) {
    return decideApprovalService.use(caller.tenantId(), approvalId, request);
  }

  @GetMapping("/internal/agents/{agentId}/suggestions")
  public SuggestionStats[] countSuggestions(
      Caller caller, @PathVariable UUID agentId, @RequestParam(defaultValue = "90") int days) {
    return decideApprovalService
        .countDecisions(caller.tenantId(), agentId, days)
        .toArray(SuggestionStats[]::new);
  }
}
