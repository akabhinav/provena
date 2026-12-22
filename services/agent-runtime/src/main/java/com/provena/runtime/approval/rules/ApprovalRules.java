package com.provena.runtime.approval.rules;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.approval.UseApproval;
import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotAllowedException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.Roles;
import com.provena.runtime.approval.model.Approval;
import com.provena.runtime.approval.model.Decide;
import java.util.Set;

/** Decides who may answer a card, and with what. */
public final class ApprovalRules {

  private static final Set<ApprovalVerdict> FOR_APPROVAL =
      Set.of(ApprovalVerdict.APPROVED, ApprovalVerdict.REJECTED, ApprovalVerdict.EDITED);
  private static final Set<ApprovalVerdict> FOR_CHECK =
      Set.of(ApprovalVerdict.HAPPENED, ApprovalVerdict.NEVER_HAPPENED);

  private ApprovalRules() {}

  public static void requireMayDecide(Approval approval, Caller caller) {
    boolean hasRole = caller.hasRole(approval.approverRole()) || caller.hasRole(Roles.ADMIN);
    if (!hasRole) {
      throw new NotAllowedException(
          "Only somebody with the role " + approval.approverRole() + " can decide this");
    }
    // Two people must agree on a risky action: the one who asked and the one who approves.
    if (approval.kind() == Approval.Kind.APPROVAL
        && approval.requestedBy().equals(caller.userId())) {
      throw new NotAllowedException("You started this, so somebody else must approve it");
    }
  }

  public static void requireFits(Approval approval, Decide decision) {
    Set<ApprovalVerdict> allowed =
        approval.kind() == Approval.Kind.CHECK ? FOR_CHECK : FOR_APPROVAL;
    if (!allowed.contains(decision.verdict())) {
      throw new InvalidRequestException("This card needs one of these answers: " + allowed);
    }
    if (decision.verdict() == ApprovalVerdict.EDITED && decision.editedArguments() == null) {
      throw new InvalidRequestException("Send the changed values");
    }
  }

  /** An approval is good only for the exact action on its card, in the exact call that asked. */
  public static boolean fits(Approval approval, UseApproval request) {
    return approval.isDecided()
        && approval.fingerprint().equals(request.fingerprint())
        && approval.callId().equals(request.callId());
  }
}
