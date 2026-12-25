package com.provena.tools.call.service;

import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.SpendLimit;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.model.SavedToolCall;
import com.provena.tools.call.repository.DailyTotalRepository;
import com.provena.tools.call.repository.ToolCallRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Saves that a write is on its way, and later how it ended. Each method is one short transaction.
 */
@Service
public class ClaimService {

  private final ToolCallRepository toolCallRepository;
  private final DailyTotalRepository dailyTotalRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public ClaimService(
      ToolCallRepository toolCallRepository,
      DailyTotalRepository dailyTotalRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.toolCallRepository = toolCallRepository;
    this.dailyTotalRepository = dailyTotalRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public Optional<SavedToolCall> findEarlier(PreparedCall call) {
    return tenantSession.inTransaction(
        call.tenantId(), () -> toolCallRepository.find(call.tenantId(), call.request().callId()));
  }

  /**
   * The day's limit does not apply to an action that a person approved, but its amount still
   * counts.
   */
  public Claim claim(PreparedCall call, boolean isApproved) {
    LocalDate day = LocalDate.now(ZoneOffset.UTC);
    SpendLimit limit = call.grant().actsAloneUpTo();
    BigDecimal dayLimit = limit == null || isApproved ? null : limit.perDay();
    return tenantSession.inTransaction(
        call.tenantId(),
        () -> {
          if (!toolCallRepository.claim(call, day)) {
            return Claim.CLAIMED_BY_ANOTHER_WORKER;
          }
          if (!dailyTotalRepository.reserveWithin(call, day, dayLimit)) {
            throw new DailyLimitReachedException();
          }
          auditRepository.add(
              call.caller(),
              "tool.send",
              call.tool().name(),
              Map.of(
                  "callId", call.request().callId(),
                  "runId", call.request().run().runId(),
                  "agentId", call.request().run().agentId(),
                  "arguments", call.request().arguments(),
                  "approvedByPerson", isApproved));
          return Claim.CLAIMED;
        });
  }

  public boolean claimAgain(PreparedCall call, SavedToolCall earlier) {
    return tenantSession.inTransaction(
        call.tenantId(),
        () ->
            toolCallRepository.claimAgain(
                call.tenantId(), call.request().callId(), earlier.sentAt()));
  }

  public void finish(PreparedCall call, ToolOutcome outcome) {
    boolean isSpent = outcome.status() == ToolOutcome.Status.FINISHED;
    String callId = call.request().callId();
    tenantSession.inTransaction(
        call.tenantId(),
        () -> {
          // Two workers may both learn the result. Only the first one settles the money.
          if (toolCallRepository.saveOutcome(call.tenantId(), callId, outcome)) {
            dailyTotalRepository.settle(call.tenantId(), callId, isSpent);
            auditRepository.add(
                call.caller(),
                "tool.finish",
                call.tool().name(),
                Map.of("callId", callId, "status", outcome.status()));
          }
        });
  }

  public void markForPersonCheck(PreparedCall call) {
    tenantSession.inTransaction(
        call.tenantId(),
        () -> toolCallRepository.markForPersonCheck(call.tenantId(), call.request().callId()));
  }

  /** Whether this worker may now send the action. */
  public enum Claim {
    CLAIMED,
    CLAIMED_BY_ANOTHER_WORKER
  }

  /** Undoes the claim, because the whole transaction is rolled back with it. */
  public static class DailyLimitReachedException extends RuntimeException {}
}
