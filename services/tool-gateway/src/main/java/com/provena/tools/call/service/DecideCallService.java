package com.provena.tools.call.service;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.approval.UseApproval;
import com.provena.contract.approval.UsedApproval;
import com.provena.contract.tool.ToolOutcome.ActionToApprove;
import com.provena.contract.tool.ToolOutcome;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.client.ApprovalClient;
import com.provena.tools.call.model.Decision;
import com.provena.tools.call.model.PolicyFacts;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.rules.ToolPolicy;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Collects the facts, asks the policy, and checks any approval. */
@Service
public class DecideCallService {

  private final TrustedRecordService trustedRecordService;
  private final ApprovalClient approvalClient;

  public DecideCallService(
      TrustedRecordService trustedRecordService, ApprovalClient approvalClient) {
    this.trustedRecordService = trustedRecordService;
    this.approvalClient = approvalClient;
  }

  /** Returns nothing if the action may go ahead. */
  public Optional<ToolOutcome> decide(PreparedCall call) {
    // Records are read again after an approval. If one has changed, the approval no longer fits.
    Map<String, Object> records =
        call.tool().risk() == ToolRisk.READ ? Map.of() : trustedRecordService.read(call);
    Decision decision = ToolPolicy.decide(factsAbout(call, records));
    return switch (decision.kind()) {
      case ALLOW -> Optional.empty();
      case DENY -> Optional.of(ToolOutcome.refused(decision.reason()));
      case ASK_PERSON -> askUnlessApproved(call, decision.reason(), records);
    };
  }

  public ToolOutcome askAboutDailyLimit(PreparedCall call) {
    Map<String, Object> records = trustedRecordService.read(call);
    return ToolOutcome.needsApproval("This would pass today's limit", action(call, records));
  }

  public ToolOutcome askToCheck(PreparedCall call) {
    return ToolOutcome.needsCheck(
        "The app could not confirm whether this happened. Please look in the app.",
        action(call, Map.of()));
  }

  public ApprovalVerdict checkedByPerson(PreparedCall call) {
    if (call.request().approvalId() == null) {
      return ApprovalVerdict.EXPIRED;
    }
    ApprovalVerdict verdict = useApproval(call, Map.of()).verdict();
    return verdict == null ? ApprovalVerdict.EXPIRED : verdict;
  }

  private Optional<ToolOutcome> askUnlessApproved(
      PreparedCall call, String reason, Map<String, Object> records) {
    boolean isApproved =
        call.request().rehearsal() != null
            ? call.request().rehearsal().isApproved()
            : call.request().approvalId() != null
                && useApproval(call, records).verdict() == ApprovalVerdict.APPROVED;
    return isApproved
        ? Optional.empty()
        : Optional.of(ToolOutcome.needsApproval(reason, action(call, records)));
  }

  private UsedApproval useApproval(PreparedCall call, Map<String, Object> records) {
    UseApproval request = new UseApproval(call.fingerprint(records), call.request().callId());
    return approvalClient.use(call.caller(), call.request().approvalId(), request);
  }

  private ActionToApprove action(PreparedCall call, Map<String, Object> records) {
    return new ActionToApprove(call.fingerprint(records), call.grant().approverRole(), records);
  }

  private PolicyFacts factsAbout(PreparedCall call, Map<String, Object> records) {
    return new PolicyFacts(
        call.grant(),
        call.tool().risk(),
        call.tool().requiredRole(),
        call.mode(),
        call.request().arguments(),
        records,
        call.caller().roles(),
        call.request().run().isForUser(),
        call.request().hasReadOutsideText());
  }
}
