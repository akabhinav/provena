package com.provena.tools.call.service;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.approval.UseApproval;
import com.provena.contract.approval.UsedApproval;
import com.provena.contract.tool.ToolOutcome;
import com.provena.contract.tool.ToolOutcome.ActionToApprove;
import com.provena.spec.RunMode;
import com.provena.spec.ToolRisk;
import com.provena.tools.call.client.ApprovalClient;
import com.provena.tools.call.model.Decision;
import com.provena.tools.call.model.PolicyFacts;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.model.SavedToolCall;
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

  /** Says what would have happened. The limit of a day does not count here, as no day fits. */
  public ToolOutcome decideInTrial(PreparedCall call) {
    Decision decision = ToolPolicy.decide(factsAbout(call, trustedRecordService.read(call)));
    return switch (decision.kind()) {
      case ALLOW -> ToolOutcome.inTrial(false, null);
      case DENY -> ToolOutcome.refused(decision.reason());
      case ASK_PERSON -> ToolOutcome.inTrial(true, decision.reason());
    };
  }

  public ToolOutcome askAboutDailyLimit(PreparedCall call) {
    Map<String, Object> records = trustedRecordService.read(call);
    return ToolOutcome.needsApproval("This would pass today's limit", action(call, records));
  }

  /** Whether a person agreed to exactly this action. The run's own word is not enough. */
  public boolean isApprovedByPerson(PreparedCall call) {
    return call.request().approvalId() != null
        && useApproval(call, trustedRecordService.read(call)).verdict() == ApprovalVerdict.APPROVED;
  }

  public ToolOutcome askToCheck(PreparedCall call, SavedToolCall earlier) {
    return ToolOutcome.needsCheck(
        "The app could not confirm whether this happened. Please look in the app.",
        action(call, tryOf(earlier)));
  }

  public ApprovalVerdict checkedByPerson(PreparedCall call, SavedToolCall earlier) {
    if (call.request().approvalId() == null) {
      return ApprovalVerdict.EXPIRED;
    }
    ApprovalVerdict verdict = useApproval(call, tryOf(earlier)).verdict();
    return verdict == null ? ApprovalVerdict.EXPIRED : verdict;
  }

  /** The answer of a person is about one try. If the next try gets lost too, we ask again. */
  private Map<String, Object> tryOf(SavedToolCall earlier) {
    return Map.of("sent_at", earlier.sentAt().toString());
  }

  private Optional<ToolOutcome> askUnlessApproved(
      PreparedCall call, String reason, Map<String, Object> records) {
    // Only a test may bring its own answer. A real action needs a real person.
    boolean isApproved =
        call.mode() == RunMode.TEST && call.request().rehearsal() != null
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
